import type { PPTShapeNode, Slide } from "../types/index"
import { mapDashType } from "../utils/line"
import { inchToPt } from "../utils/unit"

/**
 * 绘制形状到幻灯片
 */
export function drawShape(slide: Slide, node: PPTShapeNode): void {
	const options: Record<string, unknown> = {
		x: node.x,
		y: node.y,
		w: node.w,
		h: node.h,
	}

	if (node.fill) {
		if (node.fill.type === "solid") {
			const fillOptions: Record<string, unknown> = { color: node.fill.color }
			if (node.fill.transparency !== undefined) {
				fillOptions.transparency = node.fill.transparency
			}
			options.fill = fillOptions
		} else if (node.fill.type === "gradient") {
			const stops = node.fill.stops.map((stop) => {
				const stopConfig: Record<string, unknown> = {
					position: Math.round(stop.position * 100),
					color: stop.color,
				}
				if (stop.transparency !== undefined) {
					stopConfig.transparency = stop.transparency
				}
				return stopConfig
			})

			if (node.fill.gradientType === "radial") {
				options.fill = {
					type: "radialGradient",
					style: node.fill.style || "ellipse",
					stops,
					rotWithShape: node.fill.rotWithShape ?? true,
					flip: node.fill.flip ?? "none",
					tileRect: node.fill.tileRect,
				}
			} else {
				options.fill = {
					type: "linearGradient",
					stops,
					angle: node.fill.angle ?? 0,
					scaled: node.fill.scaled ?? false,
					rotWithShape: node.fill.rotWithShape ?? false,
					flip: node.fill.flip ?? "none",
					tileRect: node.fill.tileRect,
				}
			}
		}
	} else {
		options.fill = { type: "none" }
	}

	if (node.line) {
		const lineOptions: Record<string, unknown> = {
			color: node.line.color,
			width: inchToPt(node.line.width),
			dashType: mapDashType(node.line.style),
		}
		if (node.line.transparency !== undefined) {
			lineOptions.transparency = node.line.transparency
		}
		options.line = lineOptions
	} else {
		options.line = { type: "none" }
	}

	if (node.shadow) {
		options.shadow = {
			type: node.shadow.type,
			color: node.shadow.color,
			blur: node.shadow.blur,
			offset: node.shadow.offset,
			angle: node.shadow.angle,
			opacity: node.shadow.opacity,
		}
	}

	if (node.shapeType === "roundRect" && node.radius && node.radius > 0) {
		const minDimension = Math.min(node.w, node.h)
		if (minDimension > 0) {
			const maxRadius = minDimension / 2
			options.rectRadius = Math.min(node.radius, maxRadius)
		}
	}

	if (node.shapeType === "custGeom" && node.points) {
		options.points = node.points
		options.line = options.line ?? { type: "none" }
	}

	if (node.softEdge && node.softEdge > 0) {
		options.softEdge = { radius: node.softEdge }
	}

	if (node.rotate) {
		options.rotate = node.rotate
	}

	const shapeName = (node.shapeType || "rect") as Parameters<typeof slide.addShape>[0]
	slide.addShape(shapeName, options)
}
