package com.anxin.file.support;

import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import com.anxin.framework.web.exception.ServiceException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.hslf.usermodel.HSLFShape;
import org.apache.poi.hslf.usermodel.HSLFSlideShow;
import org.apache.poi.hslf.usermodel.HSLFTextShape;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFShape;
import org.apache.poi.xslf.usermodel.XSLFSlide;
import org.apache.poi.xslf.usermodel.XSLFTextShape;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * 将常见办公/文本文件抽成纯文本，供本轮注入模型（D26）。
 */
public final class DocumentTextExtractor {

    private static final int MAX_EXCEL_ROWS_PER_SHEET = 500;
    private static final int MAX_EXCEL_SHEETS = 10;

    private DocumentTextExtractor() {
    }

    /**
     * 按后缀抽文本；不支持或失败时抛业务异常或返回带说明的短文案。
     *
     * @param path   本地文件
     * @param suffix 小写后缀（无点），可空则从文件名推断
     * @return 抽出的文本（可能为空）
     */
    /**
     * 按后缀抽文本；不支持的类型直接抛业务异常。
     *
     * @param path   本地文件绝对路径
     * @param suffix 小写后缀（无点），可空则从文件名推断
     * @return 抽出的纯文本
     */
    public static String extract(Path path, String suffix) {
        if (path == null || !Files.isRegularFile(path)) {
            throw new ServiceException(404, "文件不存在，无法解析");
        }
        String ext = normalizeSuffix(suffix, path.getFileName().toString());
        if (!isExtractableExt(ext)) {
            throw new ServiceException(400,
                    "暂不支持解析该类型文件: " + (ext.isEmpty() ? "(无后缀)" : ext));
        }
        try {
            // 企业常用格式：文本 / Office / PDF
            return switch (ext) {
                case "txt", "md", "sql", "html", "java", "py", "csv", "json", "xml", "log", "body" ->
                        Files.readString(path, StandardCharsets.UTF_8);
                case "docx" -> extractDocx(path); // Apache POI XWPF
                case "doc" -> extractDoc(path);   // poi-scratchpad HWPF
                case "xlsx" -> extractXlsx(path);
                case "xls" -> extractXls(path);
                case "pptx" -> extractPptx(path);
                case "ppt" -> extractPpt(path);   // poi-scratchpad HSLF
                case "pdf" -> extractPdf(path);   // PDFBox；扫描件可能抽不出字
                default -> throw new ServiceException(400,
                        "暂不支持解析该类型文件: " + (ext.isEmpty() ? "(无后缀)" : ext));
            };
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException("解析文件失败: " + e.getMessage());
        }
    }

    /**
     * 是否可用本抽取器读成文本（供 read_file 等工具决定走抽取还是原始 UTF-8）。
     */
    public static boolean isExtractable(String suffix, String fileName) {
        return isExtractableExt(normalizeSuffix(suffix, fileName));
    }

    private static boolean isExtractableExt(String ext) {
        if (ext == null || ext.isEmpty()) {
            return false;
        }
        return switch (ext) {
            case "txt", "md", "sql", "html", "java", "py", "csv", "json", "xml", "log", "body",
                 "docx", "doc", "xlsx", "xls", "pptx", "ppt", "pdf" -> true;
            default -> false;
        };
    }

    private static String normalizeSuffix(String suffix, String fileName) {
        if (suffix != null && !suffix.isBlank()) {
            String s = suffix.trim().toLowerCase(Locale.ROOT);
            return s.startsWith(".") ? s.substring(1) : s;
        }
        if (fileName == null) {
            return "";
        }
        int i = fileName.lastIndexOf('.');
        if (i <= 0 || i == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(i + 1).toLowerCase(Locale.ROOT);
    }

    private static String extractDocx(Path path) throws IOException {
        try (InputStream in = Files.newInputStream(path);
             XWPFDocument doc = new XWPFDocument(in)) {
            StringBuilder sb = new StringBuilder();
            for (XWPFParagraph p : doc.getParagraphs()) {
                String t = p.getText();
                if (t != null && !t.isBlank()) {
                    sb.append(t.trim()).append('\n');
                }
            }
            return sb.toString().trim();
        }
    }

    private static String extractDoc(Path path) throws IOException {
        try (InputStream in = Files.newInputStream(path);
             HWPFDocument doc = new HWPFDocument(in);
             WordExtractor extractor = new WordExtractor(doc)) {
            String text = extractor.getText();
            return text != null ? text.trim() : "";
        }
    }

    private static String extractXlsx(Path path) throws IOException {
        try (InputStream in = Files.newInputStream(path);
             Workbook wb = new XSSFWorkbook(in)) {
            return extractWorkbook(wb);
        }
    }

    private static String extractXls(Path path) throws IOException {
        try (InputStream in = Files.newInputStream(path);
             Workbook wb = new HSSFWorkbook(in)) {
            return extractWorkbook(wb);
        }
    }

    private static String extractWorkbook(Workbook wb) {
        DataFormatter formatter = new DataFormatter();
        StringBuilder sb = new StringBuilder();
        int sheetCount = Math.min(wb.getNumberOfSheets(), MAX_EXCEL_SHEETS);
        for (int i = 0; i < sheetCount; i++) {
            Sheet sheet = wb.getSheetAt(i);
            if (sheet == null) {
                continue;
            }
            sb.append("## sheet: ").append(sheet.getSheetName()).append('\n');
            int rows = 0;
            for (Row row : sheet) {
                if (rows++ >= MAX_EXCEL_ROWS_PER_SHEET) {
                    sb.append("...(已截断更多行)\n");
                    break;
                }
                StringBuilder line = new StringBuilder();
                short last = row.getLastCellNum();
                for (int c = 0; c < last; c++) {
                    Cell cell = row.getCell(c);
                    if (c > 0) {
                        line.append('\t');
                    }
                    line.append(cell == null ? "" : formatter.formatCellValue(cell).trim());
                }
                String s = line.toString().trim();
                if (!s.isEmpty()) {
                    sb.append(s).append('\n');
                }
            }
        }
        return sb.toString().trim();
    }

    private static String extractPptx(Path path) throws IOException {
        try (InputStream in = Files.newInputStream(path);
             XMLSlideShow ppt = new XMLSlideShow(in)) {
            StringBuilder sb = new StringBuilder();
            int idx = 1;
            for (XSLFSlide slide : ppt.getSlides()) {
                sb.append("## slide ").append(idx++).append('\n');
                for (XSLFShape shape : slide.getShapes()) {
                    if (shape instanceof XSLFTextShape textShape) {
                        String t = textShape.getText();
                        if (t != null && !t.isBlank()) {
                            sb.append(t.trim()).append('\n');
                        }
                    }
                }
            }
            return sb.toString().trim();
        }
    }

    private static String extractPpt(Path path) throws IOException {
        try (InputStream in = Files.newInputStream(path);
             HSLFSlideShow ppt = new HSLFSlideShow(in)) {
            StringBuilder sb = new StringBuilder();
            int idx = 1;
            for (var slide : ppt.getSlides()) {
                sb.append("## slide ").append(idx++).append('\n');
                for (HSLFShape shape : slide.getShapes()) {
                    if (shape instanceof HSLFTextShape textShape) {
                        String t = textShape.getText();
                        if (t != null && !t.isBlank()) {
                            sb.append(t.trim()).append('\n');
                        }
                    }
                }
            }
            return sb.toString().trim();
        }
    }

    private static String extractPdf(Path path) throws IOException {
        String local;
        try (PDDocument doc = Loader.loadPDF(path.toFile())) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(doc);
            local = text == null ? "" : text.trim();
        }
        if (!needsOcrFallback(local)) {
            return local;
        }
        if (!Config.OCR_ENABLED) {
            return local.isBlank()
                    ? "（未能从 PDF 抽出文字，可能是扫描件/纯图片；OCR 未启用）"
                    : local;
        }
        try {
            String ocr = DashScopeVlOcr.ocrPdf(path);
            if (ocr != null && !ocr.isBlank()) {
                // 本地已足够时禁止 OCR 覆盖（防误触发浪费后仍毁掉可用正文）
                if (!isExtractFailurePlaceholder(local)
                        && local.length() >= Math.max(1, Config.OCR_MIN_TEXT_CHARS)) {
                    LogUtils.info("[extract] PDF OCR 跳过覆盖 path={} localChars={} ocrChars={}",
                            path.getFileName(), local.length(), ocr.length());
                    return local;
                }
                LogUtils.info("[extract] PDF OCR 回填 path={} localChars={} ocrChars={}",
                        path.getFileName(), local.length(), ocr.length());
                return ocr.trim();
            }
        } catch (Exception e) {
            LogUtils.warn("[extract] PDF OCR 失败 path={}: {}", path.getFileName(), e.getMessage());
            if (local.isBlank()) {
                return "（未能从 PDF 抽出文字，OCR 失败: " + e.getMessage() + "）";
            }
        }
        return local.isBlank()
                ? "（未能从 PDF 抽出文字，可能是扫描件/纯图片）"
                : local;
    }

    /**
     * 仅当本地抽字空白/过短，或已是平台失败占位句时，才走 OCR。
     * 禁止用正文中出现的「扫描件」等业务词误触发（如「合同扫描件」）。
     */
    static boolean needsOcrFallback(String localText) {
        if (localText == null || localText.isBlank()) {
            return true;
        }
        String t = localText.trim();
        if (isExtractFailurePlaceholder(t)) {
            return true;
        }
        return t.length() < Math.max(1, Config.OCR_MIN_TEXT_CHARS);
    }

    /** 平台写回的抽字失败提示（非业务正文）。 */
    static boolean isExtractFailurePlaceholder(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String t = text.trim();
        return t.startsWith("（未能从 PDF 抽出文字");
    }
}
