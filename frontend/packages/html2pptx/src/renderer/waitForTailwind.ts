import { createAbortError } from "./abort"

const TAILWIND_POLL_MS = 80
const TAILWIND_MAX_WAIT_MS = 8000

export interface TailwindReadyStatus {
	ready: boolean
	elapsedMs: number
	reason: string
}

/** 同步检测 Tailwind 是否已作用到 DOM（用于诊断） */
export function checkTailwindReady(
	iframeDocument: Document,
	iframeWindow: Window,
): TailwindReadyStatus {
	const hasTailwind = iframeDocument.querySelector('script[src*="tailwind"]')
	if (!hasTailwind) {
		return { ready: true, elapsedMs: 0, reason: "no-tailwind-script" }
	}

	const candidates = iframeDocument.querySelectorAll("[class]")
	for (const el of Array.from(candidates)) {
		if (!(el instanceof HTMLElement)) continue
		const cls = el.className
		if (typeof cls !== "string" || !cls.trim()) continue
		const style = iframeWindow.getComputedStyle(el)

		if (/\btext-white\b/.test(cls)) {
			const color = style.color
			if (color && color !== "rgb(0, 0, 0)" && color !== "rgba(0, 0, 0, 0)") {
				return { ready: true, elapsedMs: 0, reason: "text-white-applied" }
			}
		}
		if (/\bflex\b/.test(cls) && style.display === "flex") {
			return { ready: true, elapsedMs: 0, reason: "flex-applied" }
		}
		if (/\babsolute\b/.test(cls) && style.position === "absolute") {
			return { ready: true, elapsedMs: 0, reason: "absolute-applied" }
		}
	}

	return { ready: false, elapsedMs: TAILWIND_MAX_WAIT_MS, reason: "timeout-or-not-applied" }
}

function sleep(ms: number, signal?: AbortSignal): Promise<void> {
	return new Promise((resolve, reject) => {
		if (signal?.aborted) {
			reject(createAbortError())
			return
		}
		const timer = setTimeout(resolve, ms)
		signal?.addEventListener(
			"abort",
			() => {
				clearTimeout(timer)
				reject(createAbortError())
			},
			{ once: true },
		)
	})
}

/**
 * Tailwind JIT 在 script onload 后异步扫描 DOM 注入样式，需额外等待再采集布局。
 */
export async function waitForTailwindStyles({
	iframeDocument,
	iframeWindow,
	signal,
}: {
	iframeDocument: Document
	iframeWindow: Window
	signal?: AbortSignal
}): Promise<void> {
	const hasTailwind = iframeDocument.querySelector('script[src*="tailwind"]')
	if (!hasTailwind) return

	const started = Date.now()
	while (Date.now() - started < TAILWIND_MAX_WAIT_MS) {
		if (signal?.aborted) throw createAbortError()

		const candidates = iframeDocument.querySelectorAll("[class]")
		for (const el of Array.from(candidates)) {
			if (!(el instanceof HTMLElement)) continue
			const cls = el.className
			if (typeof cls !== "string" || !cls.trim()) continue
			const style = iframeWindow.getComputedStyle(el)

			if (/\btext-white\b/.test(cls)) {
				const color = style.color
				if (color && color !== "rgb(0, 0, 0)" && color !== "rgba(0, 0, 0, 0)") {
					return
				}
			}
			if (/\bflex\b/.test(cls) && style.display === "flex") return
			if (/\babsolute\b/.test(cls) && style.position === "absolute") return
			if (/\bblur-/.test(cls) && style.filter && style.filter !== "none") return
		}

		await sleep(TAILWIND_POLL_MS, signal)
	}

	const status = checkTailwindReady(iframeDocument, iframeWindow)
	if (!status.ready) {
		console.warn(
			"[html2pptx] Tailwind 等待超时，样式可能未完全加载，导出结果可能异常",
			status,
		)
	}
}
