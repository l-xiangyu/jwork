import type { PPTLinearGradientFill, PPTRadialGradientFill, PPTTextGradient } from "../types/index"
import type { Slide } from "../types/index"
import { colorToHex } from "./color"

/** pptxgenjs createColorElement 只接受 hex 字符串；传入对象会触发 (x||"").replace 崩溃 */
export function coercePptxHexColor(
	value: unknown,
	fallback = "000000",
): string {
	if (value == null || value === "") return fallback
	if (typeof value === "string") {
		const hex = colorToHex(value)
		return hex || fallback
	}
	if (typeof value === "number") {
		return colorToHex(String(value)) || fallback
	}
	if (typeof value === "object") {
		const obj = value as Record<string, unknown>
		const gradient = value as PPTTextGradient | PPTLinearGradientFill | PPTRadialGradientFill
		const stops = obj.stops as Array<{ color?: unknown }> | undefined
		if (Array.isArray(stops) && stops.length > 0) {
			const first = stops[0]
			if (first?.color != null) {
				return coercePptxHexColor(first.color, fallback)
			}
		}
		if ("color" in obj && obj.color != null) {
			return coercePptxHexColor(obj.color, fallback)
		}
		if ("stops" in gradient) {
			const first = gradient.stops?.[0]
			if (first?.color && typeof first.color === "string") {
				return first.color
			}
		}
	}
	return fallback
}

/** 导出前清洗 pptxgenjs 选项，确保所有 color 字段为 hex 字符串 */
export function sanitizePptxOptions(
	options: Record<string, unknown> | undefined,
): Record<string, unknown> | undefined {
	if (!options || typeof options !== "object") return options

	const out: Record<string, unknown> = { ...options }

	if ("color" in out) {
		out.color = coercePptxHexColor(out.color)
	}
	if ("highlight" in out && out.highlight != null) {
		out.highlight = coercePptxHexColor(out.highlight)
	}
	// text-transparent 导出为 100% 透明度时文字会消失
	if (
		typeof out.transparency === "number" &&
		out.transparency >= 100 &&
		"color" in out
	) {
		out.transparency = 0
		out.color = coercePptxHexColor(out.color, "FFFFFF")
	}

	const fill = out.fill
	if (fill && typeof fill === "object" && !Array.isArray(fill)) {
		const f = fill as Record<string, unknown>
		if (f.type !== "none") {
			out.fill = {
				type: "solid",
				color: coercePptxHexColor(f.color ?? f, "FFFFFF"),
				...(f.transparency !== undefined ? { transparency: f.transparency } : {}),
			}
		}
	}

	const line = out.line
	if (line && typeof line === "object" && !Array.isArray(line)) {
		const l = line as Record<string, unknown>
		if (l.type !== "none" && l.color != null) {
			out.line = { ...l, color: coercePptxHexColor(l.color) }
		}
	}

	const shadow = out.shadow
	if (shadow && typeof shadow === "object") {
		const s = shadow as Record<string, unknown>
		out.shadow = { ...s, color: coercePptxHexColor(s.color) }
	}

	const outline = out.outline
	if (outline && typeof outline === "object") {
		const o = outline as Record<string, unknown>
		out.outline = { ...o, color: coercePptxHexColor(o.color, "FFFFFF") }
	}

	const underline = out.underline
	if (underline && typeof underline === "object") {
		const u = underline as Record<string, unknown>
		if (u.color != null) {
			out.underline = { ...u, color: coercePptxHexColor(u.color) }
		}
	}

	if (out.border != null) {
		out.border = sanitizePptxBorder(out.border)
	}

	return out
}

function sanitizePptxBorder(border: unknown): unknown {
	if (Array.isArray(border)) {
		return border.map(sanitizePptxBorder)
	}
	if (!border || typeof border !== "object") return border
	const b = border as Record<string, unknown>
	if (b.color == null) return border
	return { ...b, color: coercePptxHexColor(b.color) }
}

function sanitizeTextRuns(text: unknown): unknown {
	if (!Array.isArray(text)) return text
	return text.map((run) => {
		if (!run || typeof run !== "object") return run
		const r = run as Record<string, unknown>
		if (!r.options || typeof r.options !== "object") return run
		return {
			...r,
			options: sanitizePptxOptions(r.options as Record<string, unknown>),
		}
	})
}

export function sanitizeTableRows(rows: unknown): unknown {
	if (!Array.isArray(rows)) return rows
	return rows.map((row) => {
		if (!Array.isArray(row)) return row
		return row.map((cell) => {
			if (!cell || typeof cell !== "object") return cell
			const c = cell as Record<string, unknown>
			if (!c.options || typeof c.options !== "object") return cell
			return {
				...c,
				options: sanitizePptxOptions(c.options as Record<string, unknown>),
			}
		})
	})
}

/** 拦截 slide API，在最后一道防线把颜色对象转成 hex */
export function guardSlideColorApi(slide: Slide): void {
	const tagged = slide as Slide & { __pptxColorGuard?: boolean }
	if (tagged.__pptxColorGuard) return
	tagged.__pptxColorGuard = true

	const origAddText = slide.addText.bind(slide)
	slide.addText = (text, options) =>
		origAddText(
			sanitizeTextRuns(text) as never,
			sanitizePptxOptions(options as Record<string, unknown>) as never,
		)

	const origAddShape = slide.addShape.bind(slide)
	slide.addShape = (shapeName, options) =>
		origAddShape(shapeName, sanitizePptxOptions(options as Record<string, unknown>) as never)

	const origAddTable = slide.addTable.bind(slide)
	slide.addTable = (rows, options) =>
		origAddTable(
			sanitizeTableRows(rows) as never,
			sanitizePptxOptions(options as Record<string, unknown>) as never,
		)
}
