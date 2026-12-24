#!/usr/bin/env python3
"""将 HTML 幻灯片转换为 PPTX。

用法:
    python convert_slides_to_pptx.py <slides_dir> <output_path>

依赖:
    pip install playwright python-pptx
    playwright install chromium
"""

import sys
import json
import os
from pathlib import Path

try:
    from playwright.sync_api import sync_playwright
    from pptx import Presentation
    from pptx.util import Inches, Pt
    from pptx.dml.color import RGBColor
    HAS_DEPS = True
except ImportError:
    HAS_DEPS = False


def convert(slides_dir: str, output_path: str):
    """读取 slides_dir 下所有 HTML 幻灯片，截图后生成 PPTX"""
    slides_dir = Path(slides_dir)
    if not slides_dir.is_dir():
        print(json.dumps({"error": f"目录不存在: {slides_dir}"}))
        sys.exit(1)

    # 收集所有 HTML 幻灯片文件（排除 index.html）
    html_files = sorted(f for f in slides_dir.glob("*.html") if f.name != "index.html")

    # 如果存在 magic.project.js，按其中 slides 数组顺序排序
    magic_config = slides_dir / "magic.project.js"
    if magic_config.exists():
        try:
            content = magic_config.read_text(encoding="utf-8")
            import re
            m = re.search(r'slides:\s*\[(.*?)\]', content, re.DOTALL)
            if m:
                ordered = re.findall(r'"([^"]+\.html)"', m.group(1))
                if ordered:
                    ordered_set = {Path(f).name for f in ordered}
                    html_files = [slides_dir / f for f in ordered if (slides_dir / f).exists()]
                    # Also add any remaining html files not in the config
                    existing = {f.name for f in html_files}
                    for f in sorted(slides_dir.glob("*.html")):
                        if f.name != "index.html" and f.name not in existing:
                            html_files.append(f)
        except Exception:
            pass  # fall back to sorted order

    if not html_files:
        print(json.dumps({"error": f"未找到 HTML 幻灯片文件: {slides_dir}"}))
        sys.exit(1)

    if not HAS_DEPS:
        print(json.dumps({"error": "缺少依赖: playwright 或 python-pptx。请执行: pip install playwright python-pptx && playwright install chromium"}))
        sys.exit(1)

    screenshots = []
    with sync_playwright() as p:
        browser = p.chromium.launch()
        page = browser.new_page(viewport={"width": 1920, "height": 1080})

        for i, html_file in enumerate(html_files):
            file_url = html_file.resolve().as_uri()
            page.goto(file_url, wait_until="networkidle")
            screenshot_path = slides_dir / f"_screenshot_{i}.png"
            page.screenshot(path=str(screenshot_path), full_page=False)
            screenshots.append(screenshot_path)
            print(f"[进度] 第 {i+1}/{len(html_files)} 页: {html_file.name}", file=sys.stderr)

        browser.close()

    if not screenshots:
        print(json.dumps({"error": "截图失败"}))
        sys.exit(1)

    # 生成 PPTX
    prs = Presentation()
    prs.slide_width = Inches(13.333)   # 1920px @ 144dpi
    prs.slide_height = Inches(7.5)     # 1080px @ 144dpi

    for i, img_path in enumerate(screenshots):
        slide = prs.slides.add_slide(prs.slide_layouts[6])  # blank layout
        slide.shapes.add_picture(str(img_path), 0, 0, prs.slide_width, prs.slide_height)
        os.remove(img_path)  # 清理截图

    prs.save(output_path)
    print(json.dumps({
        "status": "success",
        "output": output_path,
        "pages": len(screenshots)
    }))


if __name__ == "__main__":
    if len(sys.argv) < 3:
        print(json.dumps({"error": "用法: python convert_slides_to_pptx.py <slides_dir> <output_path>"}))
        sys.exit(1)
    convert(sys.argv[1], sys.argv[2])
