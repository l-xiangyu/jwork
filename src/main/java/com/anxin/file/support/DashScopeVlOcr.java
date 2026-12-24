package com.anxin.file.support;

import com.anxin.common.utils.LogUtils;
import com.anxin.config.Config;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.Iterator;

/**
 * DashScope {@code qwen-vl-ocr}：扫描件 PDF 按页渲染后 OCR（OpenAI 兼容 chat/completions）。
 * <p>
 * 说明：官方文档中「直接传 PDF」主要面向 qwen3.5-ocr Response API；
 * 用户指定 {@code qwen-vl-ocr}，故采用 PDF→图片→逐页识别。
 * <p>
 * 页图用 JPEG + 最长边限制，避免 PNG base64 触达服务端
 * {@code StreamReadConstraints} ~28MB 字符串上限（HTTP 400）。
 */
public final class DashScopeVlOcr {

    private static final ObjectMapper OM = JsonMapper.builder().build();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build();
    private static final String DEFAULT_PROMPT =
            "Please output only the text content from the image without any additional descriptions or formatting";

    private DashScopeVlOcr() {
    }

    /**
     * 对 PDF 逐页 OCR；失败抛异常由调用方决定是否回退。
     *
     * @param pdfPath PDF 绝对路径
     * @return 合并文本（含页分隔）
     */
    public static String ocrPdf(Path pdfPath) throws Exception {
        if (pdfPath == null) {
            throw new IllegalArgumentException("pdfPath 为空");
        }
        String apiKey = Config.LLM_API_KEY;
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("未配置 DASHSCOPE_API_KEY / JAI_LLM_API_KEY，无法 OCR");
        }
        int maxPages = Math.max(1, Config.OCR_MAX_PAGES);
        float dpi = Math.max(72f, Config.OCR_RENDER_DPI);
        StringBuilder out = new StringBuilder();
        int pagesDone = 0;
        try (PDDocument doc = Loader.loadPDF(pdfPath.toFile())) {
            int total = doc.getNumberOfPages();
            int limit = Math.min(total, maxPages);
            PDFRenderer renderer = new PDFRenderer(doc);
            LogUtils.info("[ocr] start pdf={} pages={}/{} model={} dpi={} maxEdge={} jpegQ={}",
                    pdfPath.getFileName(), limit, total, Config.OCR_MODEL, dpi,
                    Config.OCR_MAX_IMAGE_EDGE, Config.OCR_JPEG_QUALITY);
            com.anxin.agent.support.stage.StageProgress.documentRecognition(
                    "running",
                    "文档识别中：" + pdfPath.getFileName() + "（共 " + limit + " 页）",
                    0,
                    limit,
                    String.valueOf(pdfPath.getFileName()));
            for (int i = 0; i < limit; i++) {
                BufferedImage image = renderer.renderImageWithDPI(i, dpi, ImageType.RGB);
                String dataUrl = toCompressedImageDataUrl(image);
                String pageText = ocrImageDataUrl(apiKey, dataUrl);
                pagesDone++;
                out.append("## page ").append(i + 1).append('/').append(total).append('\n');
                if (pageText != null && !pageText.isBlank()) {
                    out.append(pageText.trim()).append('\n');
                }
                LogUtils.info("[ocr] page {}/{} chars={} dataUrlChars={}", i + 1, limit,
                        pageText == null ? 0 : pageText.length(), dataUrl.length());
                com.anxin.agent.support.stage.StageProgress.documentRecognition(
                        "running",
                        "文档识别中：" + pdfPath.getFileName() + " · 第 " + (i + 1) + "/" + limit + " 页",
                        i + 1,
                        limit,
                        String.valueOf(pdfPath.getFileName()));
            }
            if (total > limit) {
                out.append("\n（OCR 仅处理前 ").append(limit)
                        .append(" 页，总页数 ").append(total)
                        .append("；可调 JAI_OCR_MAX_PAGES）\n");
            }
        }
        String body = out.toString().trim();
        if (body.isEmpty()) {
            throw new IllegalStateException("OCR 结果为空");
        }
        return "[ocr_engine=" + Config.OCR_MODEL + " pages=" + pagesDone + "]\n" + body;
    }

    static String ocrImageDataUrl(String apiKey, String dataUrl) throws Exception {
        String url = normalizeBase(Config.LLM_BASE_URL) + "/chat/completions";
        ObjectNode body = OM.createObjectNode();
        body.put("model", Config.OCR_MODEL);
        ArrayNode messages = body.putArray("messages");
        ObjectNode user = messages.addObject();
        user.put("role", "user");
        ArrayNode content = user.putArray("content");
        ObjectNode imagePart = content.addObject();
        imagePart.put("type", "image_url");
        ObjectNode imageUrl = imagePart.putObject("image_url");
        imageUrl.put("url", dataUrl);
        ObjectNode textPart = content.addObject();
        textPart.put("type", "text");
        textPart.put("text", DEFAULT_PROMPT);

        String json = OM.writeValueAsString(body);
        int timeout = Math.max(30, Config.OCR_TIMEOUT_SECONDS);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(timeout))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("OCR HTTP " + response.statusCode() + ": "
                    + truncate(response.body(), 400));
        }
        return parseContent(response.body());
    }

    /**
     * 将页图压成 JPEG data-url；超预算则继续缩小边长 / 降质量。
     * 包内可见，便于自测。
     */
    static String toCompressedImageDataUrl(BufferedImage image) throws Exception {
        if (image == null) {
            throw new IllegalArgumentException("image 为空");
        }
        int maxEdge = Math.max(480, Config.OCR_MAX_IMAGE_EDGE);
        int maxChars = Math.max(1_000_000, Config.OCR_MAX_DATA_URL_CHARS);
        float quality = Math.min(1f, Math.max(0.35f, Config.OCR_JPEG_QUALITY / 100f));
        BufferedImage current = fitMaxEdge(image, maxEdge);
        for (int attempt = 0; attempt < 5; attempt++) {
            byte[] jpeg = encodeJpeg(current, quality);
            String b64 = Base64.getEncoder().encodeToString(jpeg);
            String dataUrl = "data:image/jpeg;base64," + b64;
            if (dataUrl.length() <= maxChars) {
                if (attempt > 0 || current.getWidth() != image.getWidth() || current.getHeight() != image.getHeight()) {
                    LogUtils.info("[ocr] image compressed attempt={} size={}x{} q={} dataUrlChars={}",
                            attempt, current.getWidth(), current.getHeight(),
                            Math.round(quality * 100), dataUrl.length());
                }
                return dataUrl;
            }
            quality = Math.max(0.4f, quality - 0.12f);
            int nextEdge = Math.max(640, (int) (Math.max(current.getWidth(), current.getHeight()) * 0.7));
            current = fitMaxEdge(current, nextEdge);
        }
        throw new IllegalStateException("OCR 页图压缩后仍超过上限 maxDataUrlChars=" + maxChars);
    }

    static BufferedImage fitMaxEdge(BufferedImage src, int maxEdge) {
        int w = src.getWidth();
        int h = src.getHeight();
        int edge = Math.max(w, h);
        if (edge <= maxEdge) {
            return src;
        }
        double scale = (double) maxEdge / (double) edge;
        int nw = Math.max(1, (int) Math.round(w * scale));
        int nh = Math.max(1, (int) Math.round(h * scale));
        BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, nw, nh);
            g.drawImage(src, 0, 0, nw, nh, null);
        } finally {
            g.dispose();
        }
        return out;
    }

    private static byte[] encodeJpeg(BufferedImage image, float quality) throws Exception {
        BufferedImage rgb = image;
        if (image.getType() != BufferedImage.TYPE_INT_RGB
                && image.getType() != BufferedImage.TYPE_3BYTE_BGR) {
            rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = rgb.createGraphics();
            try {
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
                g.drawImage(image, 0, 0, null);
            } finally {
                g.dispose();
            }
        }
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            throw new IllegalStateException("JVM 无 JPEG ImageWriter");
        }
        ImageWriter writer = writers.next();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(baos)) {
            writer.setOutput(ios);
            ImageWriteParam param = writer.getDefaultWriteParam();
            if (param.canWriteCompressed()) {
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                param.setCompressionQuality(quality);
            }
            writer.write(null, new IIOImage(rgb, null, null), param);
        } finally {
            writer.dispose();
        }
        return baos.toByteArray();
    }

    private static String parseContent(String responseBody) throws Exception {
        JsonNode root = OM.readTree(responseBody);
        JsonNode choices = root.get("choices");
        if (choices == null || !choices.isArray() || choices.isEmpty()) {
            throw new IllegalStateException("OCR 响应无 choices");
        }
        JsonNode message = choices.get(0).get("message");
        if (message == null) {
            throw new IllegalStateException("OCR 响应无 message");
        }
        JsonNode content = message.get("content");
        if (content == null || content.isNull()) {
            return "";
        }
        if (content.isTextual()) {
            return content.asString("");
        }
        // 少数实现会返回多段 content
        if (content.isArray()) {
            StringBuilder sb = new StringBuilder();
            for (JsonNode part : content) {
                if (part != null && part.get("text") != null) {
                    sb.append(part.get("text").asString(""));
                } else if (part != null && part.isTextual()) {
                    sb.append(part.asString(""));
                }
            }
            return sb.toString();
        }
        return content.toString();
    }

    private static String normalizeBase(String baseUrl) {
        String b = baseUrl == null || baseUrl.isBlank()
                ? "https://dashscope.aliyuncs.com/compatible-mode/v1"
                : baseUrl.trim();
        while (b.endsWith("/")) {
            b = b.substring(0, b.length() - 1);
        }
        return b;
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
