package com.anxin.message.support;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 项目消息撤回快照：支持 undo 恢复 status。
 * <p>
 * key = projectId；value = 被改消息的 id→原 status 映射列表快照。
 */
public final class MessageRollbackStore {

    private static final ConcurrentHashMap<String, List<StatusSnapshot>> PENDING = new ConcurrentHashMap<>();

    private MessageRollbackStore() {
    }

    /**
     * 保存撤回快照（覆盖同项目旧快照）。
     */
    public static void put(String projectId, List<StatusSnapshot> snapshots) {
        if (projectId == null || projectId.isBlank() || snapshots == null) {
            return;
        }
        PENDING.put(projectId, snapshots);
    }

    /**
     * 取出并清除快照。
     */
    public static List<StatusSnapshot> take(String projectId) {
        if (projectId == null || projectId.isBlank()) {
            return null;
        }
        return PENDING.remove(projectId);
    }

    /**
     * 是否存在待 undo 快照。
     */
    public static boolean hasPending(String projectId) {
        return projectId != null && PENDING.containsKey(projectId);
    }

    /**
     * 单条 status 快照。
     */
    public static final class StatusSnapshot {
        private final String id;
        private final String status;

        public StatusSnapshot(String id, String status) {
            this.id = id;
            this.status = status;
        }

        public String getId() {
            return id;
        }

        public String getStatus() {
            return status;
        }
    }
}
