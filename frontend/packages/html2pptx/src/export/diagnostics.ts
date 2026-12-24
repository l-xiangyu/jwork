import type { SlideConfig } from "../types/index"
import type { PPTNode } from "../types/index"
import { log, LogLevel } from "../logger"

export interface ExportDiagnostics {
	pageIndex: number
	strategy: "wysiwyg" | "vector"
	bodyBackground: string
	bodySize: string
	hasTailwindScript: boolean
	tailwindReady: boolean
	tailwindWaitMs: number
	textWhiteColor: string
	h1Text: string
	h1Color: string
	gradientTextColor: string
	elementCount: number
	nodeCounts?: Record<string, number>
	sampleTextColors?: Array<{ text: string; color: string; transparency?: number }>
}

export function collectExportDiagnostics({
	iDocument,
	iWindow,
	pageIndex,
	strategy,
	tailwindReady,
	tailwindWaitMs,
	pptNodes,
}: {
	iDocument: Document
	iWindow: Window
	pageIndex: number
	strategy: "wysiwyg" | "vector"
	tailwindReady: boolean
	tailwindWaitMs: number
	pptNodes?: PPTNode[]
}): ExportDiagnostics {
	const body = iDocument.body
	const bodyStyle = body ? iWindow.getComputedStyle(body) : null

	const whiteEl = iDocument.querySelector(".text-white")
	const h1 = iDocument.querySelector("h1")
	const gradientEl = iDocument.querySelector(".bg-clip-text")

	const nodeCounts: Record<string, number> = {}
	if (pptNodes) {
		for (const node of pptNodes) {
			nodeCounts[node.type] = (nodeCounts[node.type] ?? 0) + 1
		}
	}

	const sampleTextColors: ExportDiagnostics["sampleTextColors"] = []
	if (pptNodes) {
		for (const node of pptNodes) {
			if (node.type !== "text" || sampleTextColors.length >= 5) continue
			const textNode = node as Extract<PPTNode, { type: "text" }>
			sampleTextColors.push({
				text: String(textNode.text).slice(0, 24),
				color:
					typeof textNode.color === "string"
						? textNode.color
						: `gradient(${textNode.color.stops?.[0]?.color ?? "?"})`,
				transparency: textNode.transparency,
			})
		}
	}

	return {
		pageIndex,
		strategy,
		bodyBackground: bodyStyle?.backgroundColor ?? "n/a",
		bodySize: body ? `${body.offsetWidth}x${body.offsetHeight}` : "n/a",
		hasTailwindScript: Boolean(iDocument.querySelector('script[src*="tailwind"]')),
		tailwindReady,
		tailwindWaitMs,
		textWhiteColor: whiteEl ? iWindow.getComputedStyle(whiteEl).color : "n/a",
		h1Text: (h1?.textContent ?? "").trim().slice(0, 48),
		h1Color: h1 ? iWindow.getComputedStyle(h1).color : "n/a",
		gradientTextColor: gradientEl
			? iWindow.getComputedStyle(gradientEl).color
			: "n/a",
		elementCount: iDocument.querySelectorAll("*").length,
		nodeCounts: pptNodes ? nodeCounts : undefined,
		sampleTextColors,
	}
}

export function logExportDiagnostics(report: ExportDiagnostics): void {
	log(LogLevel.L2, `[导出诊断] 第 ${report.pageIndex + 1} 页`, report)
	// 同步打到浏览器控制台，方便用户复制反馈
	console.warn("[html2pptx][导出诊断]", JSON.stringify(report, null, 2))
}
