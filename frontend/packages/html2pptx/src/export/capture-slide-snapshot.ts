import { snapdom } from "@zumer/snapdom"
import type { SlideConfig } from "../types/index"
import { log, LogLevel } from "../logger"

/**
 * 整页截图 — 与浏览器预览所见一致（所见即所得）
 */
export async function captureSlideSnapshot(
	iDocument: Document,
	config: SlideConfig,
): Promise<string> {
	const body = iDocument.body
	if (!body) {
		throw new Error("[captureSlideSnapshot] document.body 不存在")
	}

	const result = await snapdom(body, {
		embedFonts: true,
		cache: "auto",
		scale: 2,
		width: config.htmlWidth,
		height: config.htmlHeight,
	} as Parameters<typeof snapdom>[1])

	const canvas = await result.toCanvas()
	log(LogLevel.L2, "整页截图完成", {
		canvasWidth: canvas.width,
		canvasHeight: canvas.height,
		bodyWidth: body.offsetWidth,
		bodyHeight: body.offsetHeight,
	})

	const dataUrl = canvas.toDataURL("image/png")
	if (!dataUrl || dataUrl.length < 100) {
		throw new Error("[captureSlideSnapshot] 截图结果为空")
	}
	return dataUrl
}
