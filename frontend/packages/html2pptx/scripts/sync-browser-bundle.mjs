import { copyFileSync, mkdirSync } from "node:fs"
import { dirname, resolve } from "node:path"
import { fileURLToPath } from "node:url"

const pkgRoot = resolve(fileURLToPath(new URL("..", import.meta.url)))
const src = resolve(pkgRoot, "dist-browser/html2pptx.umd.cjs")
const targets = [
	resolve(pkgRoot, "../../public/html2pptx/html2pptx.umd.cjs"),
	resolve(pkgRoot, "../../../src/main/resources/frontend/html2pptx/html2pptx.umd.cjs"),
]

for (const dest of targets) {
	mkdirSync(dirname(dest), { recursive: true })
	copyFileSync(src, dest)
	console.log(`[html2pptx] synced ${dest}`)
}
