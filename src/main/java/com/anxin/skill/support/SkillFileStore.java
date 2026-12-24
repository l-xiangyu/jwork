package com.anxin.skill.support;

import com.anxin.config.Config;
import com.anxin.framework.web.exception.ServiceException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * 技能目录与 SKILL.md 文件读写、目录扫描。
 * <p>
 * 路径约定：
 * <ul>
 *   <li>内置：{@code {SKILLS_DIR}/{skillName}/SKILL.md}</li>
 *   <li>用户：{@code {SKILLS_DIR}/users/{userId}/{skillName}/SKILL.md}</li>
 * </ul>
 */
public final class SkillFileStore {

    /** 用户技能子目录名（与内置技能平级，扫描时跳过） */
    public static final String USERS_SUBDIR = "users";
    /** 内置技能在 DB 中的 create_by 占位，避免与多用户同名冲突 */
    public static final String SYSTEM_OWNER = "1";
    /** SKILL 主文件名 */
    public static final String SKILL_FILE_NAME = "SKILL.md";
    /** 内置技能来源标识 */
    public static final String SOURCE_SYSTEM = "system";
    /** 用户创建技能来源标识 */
    public static final String SOURCE_USER = "user";
    /** 启用状态 */
    public static final String STATUS_ACTIVE = "active";
    /** 停用状态 */
    public static final String STATUS_INACTIVE = "inactive";

    private SkillFileStore() {
    }

    /**
     * 解析技能根目录绝对路径（支持相对项目根或绝对路径配置）。
     *
     * @return 规范化后的根目录 Path
     */
    public static Path skillsRoot() {
        Path configured = Paths.get(Config.SKILLS_DIR);
        if (configured.isAbsolute()) {
            return configured.normalize();
        }
        return Paths.get(System.getProperty("user.dir")).resolve(configured).normalize();
    }

    /**
     * 校验技能名合法性，防止路径穿越与非法字符。
     *
     * @param name 原始技能名
     * @return 去空白后的安全技能名
     */
    public static String validateSkillName(String name) {
        if (name == null || name.isBlank()) {
            throw new ServiceException("技能名称不能为空");
        }
        String trimmed = name.trim();
        if (trimmed.contains("..") || trimmed.contains("/") || trimmed.contains("\\")) {
            throw new ServiceException("技能名称非法: " + trimmed);
        }
        if (!trimmed.matches("^[a-zA-Z0-9][a-zA-Z0-9._-]*$")) {
            throw new ServiceException("技能名称仅允许字母、数字、点、下划线、连字符: " + trimmed);
        }
        return trimmed;
    }

    /**
     * 校验用户 ID，防止路径穿越。
     */
    public static String validateUserId(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new ServiceException("用户 ID 不能为空");
        }
        String trimmed = userId.trim();
        if (trimmed.contains("..") || trimmed.contains("/") || trimmed.contains("\\")) {
            throw new ServiceException("用户 ID 非法: " + trimmed);
        }
        return trimmed;
    }

    /**
     * 内置技能目录（根目录直下）。
     */
    public static Path skillDir(String skillName) {
        Path dir = skillsRoot().resolve(validateSkillName(skillName)).normalize();
        if (!dir.startsWith(skillsRoot())) {
            throw new ServiceException("技能路径非法");
        }
        return dir;
    }

    /**
     * SKILL.md 文件绝对路径。
     *
     * @param skillName 技能名
     * @return SKILL.md Path
     */
    public static Path skillFile(String skillName) {
        return skillDir(skillName).resolve(SKILL_FILE_NAME);
    }

    /**
     * 用户技能目录：{@code users/{userId}/{skillName}}。
     */
    public static Path userSkillDir(String userId, String skillName) {
        Path usersRoot = skillsRoot().resolve(USERS_SUBDIR).resolve(validateUserId(userId)).normalize();
        Path dir = usersRoot.resolve(validateSkillName(skillName)).normalize();
        if (!dir.startsWith(skillsRoot())) {
            throw new ServiceException("用户技能路径非法");
        }
        return dir;
    }

    /**
     * 用户 SKILL.md 路径。
     */
    public static Path userSkillFile(String userId, String skillName) {
        return userSkillDir(userId, skillName).resolve(SKILL_FILE_NAME);
    }

    /**
     * 读取内置技能全文。
     */
    public static String readContent(String skillName) {
        Path file = skillFile(skillName);
        if (!Files.isRegularFile(file)) {
            throw new ServiceException(404, "技能不存在: " + skillName);
        }
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ServiceException("读取技能失败: " + e.getMessage());
        }
    }

    /**
     * 规范化技能包内相对路径：禁止空、绝对路径与 {@code ..}。
     *
     * @param relativePath 原始相对路径
     * @return 使用 {@code /} 的相对路径
     */
    public static String normalizePackageRelativePath(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            throw new ServiceException("技能包内路径不能为空");
        }
        String normalized = relativePath.trim().replace('\\', '/');
        while (normalized.startsWith("./")) {
            normalized = normalized.substring(2);
        }
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        if (normalized.isBlank() || normalized.contains("..")) {
            throw new ServiceException("技能包内路径非法: " + relativePath);
        }
        for (String part : normalized.split("/")) {
            if (part.isBlank() || ".".equals(part) || "..".equals(part)) {
                throw new ServiceException("技能包内路径非法: " + relativePath);
            }
        }
        return normalized;
    }

    /**
     * 在技能包根目录下解析相对文件路径（防穿越）。
     *
     * @param packageRoot  技能目录（含 SKILL.md 的那一层）
     * @param relativePath 包内相对路径
     * @return 规范化后的绝对文件 Path
     */
    public static Path resolvePackageFile(Path packageRoot, String relativePath) {
        if (packageRoot == null) {
            throw new ServiceException("技能包根目录为空");
        }
        Path root = packageRoot.normalize();
        String rel = normalizePackageRelativePath(relativePath);
        Path file = root.resolve(rel).normalize();
        if (!file.startsWith(root)) {
            throw new ServiceException("技能包内路径非法: " + relativePath);
        }
        return file;
    }

    /**
     * 读取技能包内相对路径文本文件。
     *
     * @param packageRoot 技能目录
     * @param relativePath 包内相对路径
     * @param maxBytes     允许的最大字节数（含）
     * @return UTF-8 全文
     */
    public static String readPackageRelative(Path packageRoot, String relativePath, int maxBytes) {
        Path file = resolvePackageFile(packageRoot, relativePath);
        if (!Files.isRegularFile(file)) {
            throw new ServiceException(404, "技能包文件不存在: " + normalizePackageRelativePath(relativePath));
        }
        try {
            long size = Files.size(file);
            if (maxBytes > 0 && size > maxBytes) {
                throw new ServiceException("技能包文件过大（>" + maxBytes + " bytes）: "
                        + normalizePackageRelativePath(relativePath));
            }
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (ServiceException e) {
            throw e;
        } catch (IOException e) {
            throw new ServiceException("读取技能包文件失败: " + e.getMessage());
        }
    }

    /**
     * 写入技能包内相对路径文件（自动创建父目录）。
     *
     * @param packageRoot  技能目录
     * @param relativePath 包内相对路径
     * @param data         文件字节
     */
    public static void writePackageRelative(Path packageRoot, String relativePath, byte[] data) {
        Path file = resolvePackageFile(packageRoot, relativePath);
        try {
            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.write(file, data != null ? data : new byte[0]);
        } catch (IOException e) {
            throw new ServiceException("写入技能包文件失败: " + e.getMessage());
        }
    }

    /**
     * zip 内 SKILL.md 所在包前缀，如 {@code foo/SKILL.md} → {@code foo/}；根级 → 空串。
     */
    public static String zipPackageRootPrefix(String skillMdEntry) {
        if (skillMdEntry == null || skillMdEntry.isBlank()) {
            return "";
        }
        String normalized = skillMdEntry.replace('\\', '/');
        int slash = normalized.lastIndexOf('/');
        if (slash < 0) {
            return "";
        }
        return normalized.substring(0, slash + 1);
    }

    /**
     * 判断 zip 条目是否属于某个技能包根；根级包不吞其它非空包前缀下的文件。
     */
    public static boolean zipEntryBelongsToPackage(String entryName,
                                                   String zipRoot,
                                                   List<String> allRoots) {
        if (entryName == null) {
            return false;
        }
        String name = entryName.replace('\\', '/');
        String root = zipRoot != null ? zipRoot : "";
        if (!root.isEmpty()) {
            return name.startsWith(root);
        }
        if (allRoots != null) {
            for (String other : allRoots) {
                if (other != null && !other.isEmpty() && name.startsWith(other)) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * 按库表 {@code file_path}（相对 {@link #skillsRoot()}）读取技能正文。
     * <p>
     * 禁止绝对路径与路径穿越；仅允许落在技能根目录内的相对路径。
     *
     * @param relativePath 相对技能根的路径，如 {@code foo/SKILL.md}
     * @return 文件 UTF-8 全文
     */
    public static String readByRelativePath(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            throw new ServiceException(404, "技能路径为空");
        }
        String normalized = relativePath.trim().replace('\\', '/');
        if (normalized.startsWith("/") || normalized.contains("..")) {
            throw new ServiceException("技能路径非法: " + relativePath);
        }
        Path root = skillsRoot();
        Path file = root.resolve(normalized).normalize();
        if (!file.startsWith(root)) {
            throw new ServiceException("技能路径非法: " + relativePath);
        }
        if (!Files.isRegularFile(file)) {
            throw new ServiceException(404, "技能文件不存在: " + relativePath);
        }
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ServiceException("读取技能失败: " + e.getMessage());
        }
    }

    /**
     * 读取用户技能；若尚未迁移，回退读根目录下的旧路径。
     */
    public static String readUserContent(String userId, String skillName) {
        Path file = userSkillFile(userId, skillName);
        if (!Files.isRegularFile(file)) {
            Path legacy = skillFile(skillName);
            if (Files.isRegularFile(legacy)) {
                file = legacy;
            } else {
                throw new ServiceException(404, "技能不存在: " + skillName);
            }
        }
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ServiceException("读取技能失败: " + e.getMessage());
        }
    }

    /**
     * 写入用户 SKILL.md。
     */
    public static void writeUserContent(String userId, String skillName, String content) {
        Path dir = userSkillDir(userId, skillName);
        Path file = dir.resolve(SKILL_FILE_NAME);
        try {
            Files.createDirectories(dir);
            Files.writeString(file, content == null ? "" : content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ServiceException("写入技能失败: " + e.getMessage());
        }
    }

    /**
     * 删除用户技能目录。
     */
    public static void deleteUserSkillDir(String userId, String skillName) {
        deleteDirIfExists(userSkillDir(userId, skillName));
    }

    private static void deleteDirIfExists(Path dir) {
        if (!Files.exists(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException e) {
                    throw new ServiceException("删除技能目录失败: " + e.getMessage());
                }
            });
        } catch (IOException e) {
            throw new ServiceException("删除技能目录失败: " + e.getMessage());
        }
    }

    /**
     * 写入内置 SKILL.md（自动创建父目录）。
     */
    public static void writeContent(String skillName, String content) {
        Path dir = skillDir(skillName);
        Path file = dir.resolve(SKILL_FILE_NAME);
        try {
            Files.createDirectories(dir);
            Files.writeString(file, content == null ? "" : content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ServiceException("写入技能失败: " + e.getMessage());
        }
    }

    /**
     * 递归删除技能目录（用于删除用户技能或写库失败回滚）。
     *
     * @param skillName 技能名
     */
    public static void deleteSkillDir(String skillName) {
        deleteDirIfExists(skillDir(skillName));
    }

    /**
     * 扫描技能根目录：每个子目录含 SKILL.md 即视为一个技能。
     * <p>
     * 用于 skillmarket 实时列表、reload 同步 DB。跳过 {@code _} 开头的内部目录。
     *
     * @return 扫描结果列表
     */
    public static List<ScannedSkill> scanDirectory() {
        Path root = skillsRoot();
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        List<ScannedSkill> result = new ArrayList<>();
        try (Stream<Path> dirs = Files.list(root)) {
            dirs.filter(Files::isDirectory)
                .sorted(Comparator.comparing(path -> path.getFileName().toString().toLowerCase(Locale.ROOT)))
                .forEach(dir -> {
                    Path skillMd = dir.resolve(SKILL_FILE_NAME);
                    if (!Files.isRegularFile(skillMd)) {
                        return;
                    }
                    String dirName = dir.getFileName().toString();
                    // _shared、users 等内部目录不参与内置技能扫描
                    if (dirName.startsWith("_") || USERS_SUBDIR.equals(dirName)) {
                        return;
                    }
                    try {
                        String content = Files.readString(skillMd, StandardCharsets.UTF_8);
                        Map<String, String> meta = SkillFrontmatterParser.parse(content);
                        ScannedSkill scanned = new ScannedSkill();
                        scanned.setSkillName(meta.getOrDefault("name", dirName));
                        scanned.setNameCn(meta.get("name-cn"));
                        scanned.setDescription(firstLine(meta.get("description")));
                        scanned.setFilePath(root.relativize(skillMd).toString().replace('\\', '/'));
                        scanned.setContent(content);
                        result.add(scanned);
                    } catch (IOException ignored) {
                        // 单目录读取失败不影响整体扫描
                    }
                });
        } catch (IOException e) {
            throw new ServiceException("扫描技能目录失败: " + e.getMessage());
        }
        return result;
    }

    /**
     * 取多行文本首行作为列表描述摘要。
     */
    private static String firstLine(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        int idx = text.indexOf('\n');
        return idx >= 0 ? text.substring(0, idx).trim() : text.trim();
    }

    /**
     * 目录扫描单条结果（内存对象，不落库）。
     */
    public static class ScannedSkill {
        private String skillName;
        private String nameCn;
        private String description;
        private String filePath;
        private String content;

        public String getSkillName() {
            return skillName;
        }

        public void setSkillName(String skillName) {
            this.skillName = skillName;
        }

        public String getNameCn() {
            return nameCn;
        }

        public void setNameCn(String nameCn) {
            this.nameCn = nameCn;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public String getFilePath() {
            return filePath;
        }

        public void setFilePath(String filePath) {
            this.filePath = filePath;
        }

        public String getContent() {
            return content;
        }

        public void setContent(String content) {
            this.content = content;
        }
    }
}
