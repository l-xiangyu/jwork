package com.anxin.agent.support.spill;

import com.anxin.agent.support.WorkspacePathAdapter;
import com.anxin.common.utils.LogUtils;
import com.anxin.workspace.WorkspaceConstants;
import com.anxin.workspace.support.WorkspacePathHelper;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Spill 过期清理（jai_spill/http；兼清历史 jai_spill/tool 残留）：启动补跑 + 定时触发。
 * <p>
 * 删除 body 时只使用「meta 文件名 → 约定 path」，不信任 meta 内可被篡改的 {@code path} 字段。
 */
@Component
public class HttpSpillGcScheduler {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private final WorkspacePathAdapter pathAdapter;
    private final ObjectMapper objectMapper;

    public HttpSpillGcScheduler(WorkspacePathAdapter pathAdapter, ObjectMapper objectMapper) {
        this.pathAdapter = pathAdapter;
        this.objectMapper = objectMapper;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        try {
            runGc("startup");
        } catch (Exception e) {
            LogUtils.warn("[http_spill_gc] 启动扫描失败: {}", e.getMessage());
        }
    }

    public void scheduledGc() {
        try {
            runGc("scheduled");
        } catch (Exception e) {
            LogUtils.warn("[http_spill_gc] 定时扫描失败: {}", e.getMessage());
        }
    }

    void runGc(String reason) {
        Path projectsRoot = WorkspacePathHelper.workspaceRoot()
                .resolve(WorkspaceConstants.DATA_TYPE)
                .normalize();
        if (!Files.isDirectory(projectsRoot)) {
            return;
        }
        int expired = 0;
        int scanned = 0;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(projectsRoot)) {
            for (Path projectDir : stream) {
                if (!Files.isDirectory(projectDir)) {
                    continue;
                }
                String projectId = projectDir.getFileName().toString();
                expired += gcPrefix(projectId, HttpSpillConstants.HTTP_PREFIX, HttpSpillConstants::bodyPath);
                expired += gcPrefix(projectId, HttpSpillConstants.TOOL_PREFIX, HttpSpillConstants::toolBodyPath);
                scanned++;
            }
        } catch (Exception e) {
            LogUtils.warn("[http_spill_gc] 列举项目失败 reason={}: {}", reason, e.getMessage());
            return;
        }
        if (expired > 0 || "startup".equals(reason)) {
            LogUtils.info("[http_spill_gc] reason={} projects={} expiredFiles={}", reason, scanned, expired);
        }
    }

    @FunctionalInterface
    interface BodyPathFn {
        String apply(String requestId);
    }

    private int gcPrefix(String projectId, String prefix, BodyPathFn bodyPathFn) {
        List<String> names;
        try {
            names = pathAdapter.listDir(projectId, prefix);
        } catch (Exception e) {
            return 0;
        }
        Set<String> metaIds = new HashSet<>();
        Set<String> bodyIds = new HashSet<>();
        for (String name : names) {
            if (name == null || name.endsWith("/")) {
                continue;
            }
            String metaId = SpillPathSafety.requestIdFromMetaFileName(name);
            if (!metaId.isEmpty()) {
                metaIds.add(metaId.toLowerCase());
            }
            String bodyId = SpillPathSafety.requestIdFromBodyFileName(name);
            if (!bodyId.isEmpty()) {
                bodyIds.add(bodyId.toLowerCase());
            }
        }

        int deleted = 0;
        OffsetDateTime now = OffsetDateTime.now(ZONE);
        for (String name : names) {
            if (name == null || name.endsWith("/") || !name.endsWith(HttpSpillConstants.META_SUFFIX)) {
                continue;
            }
            String requestId = SpillPathSafety.requestIdFromMetaFileName(name);
            if (requestId.isEmpty()) {
                continue;
            }
            String metaRel = prefix + "/" + name;
            try {
                String metaText = pathAdapter.readText(projectId, metaRel);
                JsonNode meta = objectMapper.readTree(metaText);
                String expiresAt = meta.path("expires_at").asString("");
                if (expiresAt == null || expiresAt.isBlank()) {
                    continue;
                }
                OffsetDateTime expires = OffsetDateTime.parse(expiresAt);
                if (expires.isAfter(now)) {
                    continue;
                }
                // 信任文件名 stem，不信任 meta.path（可被工作区手改指向业务文件）
                String trustedId = SpillPathSafety.resolveTrustedRequestId(
                        name, meta.path("request_id").asString(""));
                if (trustedId.isEmpty()) {
                    continue;
                }
                String bodyRel = bodyPathFn.apply(trustedId);
                if (!SpillPathSafety.isSafeBodyUnderPrefix(prefix, bodyRel)) {
                    LogUtils.warn("[http_spill_gc] 拒绝非约定 body 路径 projectId={} bodyRel={}",
                            projectId, bodyRel);
                    continue;
                }
                if (pathAdapter.purgeFileQuietly(projectId, bodyRel)) {
                    deleted++;
                }
                if (pathAdapter.purgeFileQuietly(projectId, metaRel)) {
                    deleted++;
                }
            } catch (Exception e) {
                LogUtils.warn("[http_spill_gc] 处理 meta 失败 projectId={} name={}: {}",
                        projectId, name, e.getMessage());
            }
        }

        // 无主 .body（meta 写失败或 meta 被删）：直接清理，避免永不清
        for (String bodyId : bodyIds) {
            if (metaIds.contains(bodyId)) {
                continue;
            }
            String bodyRel = bodyPathFn.apply(bodyId);
            if (!SpillPathSafety.isSafeBodyUnderPrefix(prefix, bodyRel)) {
                continue;
            }
            if (pathAdapter.purgeFileQuietly(projectId, bodyRel)) {
                deleted++;
                LogUtils.info("[http_spill_gc] 清理无主 body projectId={} path={}", projectId, bodyRel);
            }
        }
        return deleted;
    }
}
