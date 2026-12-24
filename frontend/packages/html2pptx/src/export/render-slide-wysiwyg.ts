import type { SlideConfig, Slide } from "../types/index"
import type { SandboxInstance } from "../renderer/createSandbox"
import { log, LogLevel } from "../logger"
import { ensureNotAborted } from "./abort-guard"
import { captureSlideSnapshot } from "./capture-slide-snapshot"
import { collectExportDiagnostics, logExportDiagnostics } from "./diagnostics"
import { checkTailwindReady } from "../renderer/waitForTailwind"

export interface RenderSlideWysiwygInput {
	config: SlideConfig
	html: string
	sandbox: SandboxInstance
	slide: Slide
	signal: AbortSignal
	pageIndex: number
}

/**
 * 所见即所得导出：整页截图 → 单张全屏图片写入 PPTX
 */
export async function renderSlideWysiwyg({
	config,
	html,
	sandbox,
	slide,
	signal,
	pageIndex,
}: RenderSlideWysiwygInput): Promise<void> {
	ensureNotAborted(signal)
	const { iWindow, iDocument } = await sandbox.render(html, { signal })
	ensureNotAborted(signal)

	const tailwindStatus = checkTailwindReady(iDocument, iWindow)
	if (!tailwindStatus.ready) {
		log(LogLevel.L3, "Tailwind 可能未完全生效，截图仍继续", tailwindStatus)
	}

	const diagnostics = collectExportDiagnostics({
		iDocument,
		iWindow,
		pageIndex,
		strategy: "wysiwyg",
		tailwindReady: tailwindStatus.ready,
		tailwindWaitMs: tailwindStatus.elapsedMs,
	})
	logExportDiagnostics(diagnostics)

	const dataUrl = await captureSlideSnapshot(iDocument, config)
	ensureNotAborted(signal)

	slide.addImage({
		x: 0,
		y: 0,
		w: config.slideWidth,
		h: config.slideHeight,
		data: dataUrl,
	})

	log(LogLevel.L2, `第 ${pageIndex + 1} 页 WYSIWYG 截图已写入`, {
		imageChars: dataUrl.length,
	})
}
