package com.anxin.file.support;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/**
 * OCR 触发条件 + 页图压缩自测（不调外网）。
 */
public final class DocumentOcrSmoke {

    private DocumentOcrSmoke() {
    }

    public static void main(String[] args) {
        String report = runAll();
        System.out.println(report);
        if (!report.contains("ALL_PASS")) {
            System.exit(1);
        }
    }

    public static String runAll() {
        StringBuilder sb = new StringBuilder();
        try {
            assertTrue(DocumentTextExtractor.needsOcrFallback(""), "empty");
            assertTrue(DocumentTextExtractor.needsOcrFallback("短"), "short");
            assertTrue(DocumentTextExtractor.needsOcrFallback("（未能从 PDF 抽出文字，可能是扫描件/纯图片）"), "placeholder");
            assertTrue(!DocumentTextExtractor.needsOcrFallback("x".repeat(200)), "long");
            // 业务正文含「合同扫描件」不得误触发 OCR（曾导致法律尽调 4 万字仍全页 OCR）
            String legalSnippet = "根据公司提供的征信报告、合同扫描件，报告期内，香农新材已经履行完毕"
                    + "或正在履行或将要履行的且可能对其生产经营有重大影响的合同。".repeat(3);
            assertTrue(legalSnippet.length() >= 80, "snippet_len");
            assertTrue(!DocumentTextExtractor.needsOcrFallback(legalSnippet), "business_scan_word");
            assertTrue(DocumentTextExtractor.isExtractFailurePlaceholder(
                    "（未能从 PDF 抽出文字，OCR 失败: boom）"), "placeholder_prefix");
            assertTrue(!DocumentTextExtractor.isExtractFailurePlaceholder(legalSnippet), "not_placeholder");
            sb.append("PASS needsOcrFallback\n");

            // 大图压缩：不必真造 5000×7000（易 OOM）；2049 边长即可触发 fitMaxEdge
            BufferedImage huge = new BufferedImage(2049, 2800, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = huge.createGraphics();
            try {
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, 2049, 2800);
                g.setColor(Color.DARK_GRAY);
                for (int y = 0; y < 2800; y += 40) {
                    g.drawString("OCR compress selftest line " + y, 40, y + 20);
                }
            } finally {
                g.dispose();
            }
            String dataUrl = DashScopeVlOcr.toCompressedImageDataUrl(huge);
            assertTrue(dataUrl.startsWith("data:image/jpeg;base64,"), "jpeg prefix");
            assertTrue(dataUrl.length() < 12_000_000, "under budget got=" + dataUrl.length());
            BufferedImage fitted = DashScopeVlOcr.fitMaxEdge(huge, 2048);
            assertTrue(Math.max(fitted.getWidth(), fitted.getHeight()) <= 2048, "maxEdge");
            sb.append("PASS imageCompress dataUrlChars=").append(dataUrl.length()).append('\n');
            sb.append("ALL_PASS");
        } catch (AssertionError | Exception e) {
            sb.append("FAIL: ").append(e.getMessage());
            e.printStackTrace();
        }
        return sb.toString();
    }

    private static void assertTrue(boolean c, String m) {
        if (!c) {
            throw new AssertionError(m);
        }
    }
}
