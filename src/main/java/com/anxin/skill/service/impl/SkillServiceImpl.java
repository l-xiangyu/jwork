package com.anxin.skill.service.impl;

import com.anxin.config.Config;
import com.anxin.skill.domain.AiSkillPackage;
import com.anxin.skill.domain.AiUserSkill;
import com.anxin.skill.domain.vo.SkillAdminItemVO;
import com.anxin.skill.domain.vo.SkillMarketItemVO;
import com.anxin.skill.domain.vo.UserSkillItemVO;
import com.anxin.skill.mapper.AiSkillPackageMapper;
import com.anxin.skill.mapper.AiUserSkillMapper;
import com.anxin.skill.service.ISkillService;
import com.anxin.skill.support.SkillFileStore;
import com.anxin.skill.support.SkillFileStore.ScannedSkill;
import com.anxin.skill.support.SkillFrontmatterParser;
import com.anxin.skill.support.SkillUserContext;
import com.anxin.framework.web.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * 技能管理服务实现。
 * <p>
 * 存储策略：SKILL.md 正文在文件系统；{@code ai_skill_package} 存元数据；
 * {@code ai_user_skill} 存用户「已添加」关系。市场列表查库；重载时扫盘同步元数据。
 */
@Service
public class SkillServiceImpl implements ISkillService {

    private final AiSkillPackageMapper skillPackageMapper;
    private final AiUserSkillMapper userSkillMapper;

    /**
     * 构造注入 Mapper。
     */
    public SkillServiceImpl(AiSkillPackageMapper skillPackageMapper,
                            AiUserSkillMapper userSkillMapper) {
        this.skillPackageMapper = skillPackageMapper;
        this.userSkillMapper = userSkillMapper;
    }

    /**
     * {@inheritDoc}
     * <p>
     * 只查库。内置 {@code source=system} + 当前用户 {@code source=user}；内置 inactive 不对用户展示。
     */
    @Override
    public List<SkillMarketItemVO> listMarketplace() {
        String userId = SkillUserContext.currentUserId();
        Map<String, SkillMarketItemVO> merged = new LinkedHashMap<>();

        for (AiSkillPackage row : skillPackageMapper.selectAll(null, SkillFileStore.SOURCE_SYSTEM)) {
            if (row == null || row.getSkillName() == null || row.getSkillName().isBlank()) {
                continue;
            }
            SkillMarketItemVO item = toMarketItemFromDb(row);
            if (SkillFileStore.STATUS_INACTIVE.equals(item.getStatus())) {
                continue;
            }
            merged.put(item.getName(), item);
        }

        for (AiSkillPackage row : skillPackageMapper.selectByCreateBy(userId)) {
            SkillMarketItemVO item = toMarketItemFromDb(row);
            merged.put(item.getName(), item);
        }

        return merged.values().stream()
            .sorted(Comparator.comparing(SkillMarketItemVO::getName, String.CASE_INSENSITIVE_ORDER))
            .toList();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<SkillMarketItemVO> listLibraryAddableSkills() {
        Set<String> added = new HashSet<>();
        Map<String, Object> userSkills = listUserSkills();
        Object raw = userSkills != null ? userSkills.get("skills") : null;
        if (raw instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof UserSkillItemVO vo && vo.getSkillName() != null) {
                    added.add(vo.getSkillName());
                } else if (item instanceof Map<?, ?> m && m.get("skillName") != null) {
                    added.add(String.valueOf(m.get("skillName")));
                }
            }
        }
        List<SkillMarketItemVO> out = new ArrayList<>();
        for (SkillMarketItemVO sk : listMarketplace()) {
            if (sk == null || sk.getName() == null) {
                continue;
            }
            boolean enabled = !SkillFileStore.STATUS_INACTIVE.equals(sk.getStatus());
            if (!enabled) {
                continue;
            }
            if (SkillFileStore.SOURCE_SYSTEM.equals(sk.getSource())) {
                if (added.contains(sk.getName())) {
                    out.add(sk);
                }
            } else {
                out.add(sk);
            }
        }
        return out;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<SkillMarketItemVO> resolveAllowedSkills(List<String> agentSkillNames) {
        List<SkillMarketItemVO> library = listLibraryAddableSkills();
        if (agentSkillNames == null || agentSkillNames.isEmpty()) {
            return library;
        }

        LinkedHashSet<String> wanted = new LinkedHashSet<>();
        for (String raw : agentSkillNames) {
            if (raw != null && !raw.isBlank()) {
                wanted.add(raw.trim());
            }
        }
        if (wanted.isEmpty()) {
            return library;
        }

        Map<String, SkillMarketItemVO> libraryByName = new LinkedHashMap<>();
        for (SkillMarketItemVO sk : library) {
            if (sk != null && sk.getName() != null && !sk.getName().isBlank()) {
                libraryByName.put(sk.getName().trim(), sk);
            }
        }

        // 一次查出名单内可见包（同名 user 优先已 ORDER BY），再内存判 inactive + 库规则
        String userId = SkillUserContext.currentUserId();
        List<AiSkillPackage> rows = skillPackageMapper.selectVisibleByNames(new ArrayList<>(wanted), userId);
        Map<String, AiSkillPackage> visibleByName = new LinkedHashMap<>();
        if (rows != null) {
            for (AiSkillPackage row : rows) {
                if (row == null || row.getSkillName() == null || row.getSkillName().isBlank()) {
                    continue;
                }
                String n = row.getSkillName().trim();
                // ORDER BY user 在前：同名只保留第一条
                visibleByName.putIfAbsent(n, row);
            }
        }

        List<SkillMarketItemVO> out = new ArrayList<>();
        for (String name : wanted) {
            AiSkillPackage row = visibleByName.get(name);
            if (row == null) {
                continue;
            }
            if (SkillFileStore.STATUS_INACTIVE.equals(row.getStatus())) {
                continue;
            }
            SkillMarketItemVO allowed = libraryByName.get(name);
            if (allowed == null) {
                continue;
            }
            out.add(allowed);
        }
        return out;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String loadSkillBody(String name) {
        String skillName = SkillFileStore.validateSkillName(name);
        String userId = SkillUserContext.currentUserId();
        AiSkillPackage row = skillPackageMapper.selectVisibleByName(skillName, userId);
        if (row == null) {
            throw new ServiceException(404, "技能不存在: " + skillName);
        }
        if (SkillFileStore.STATUS_INACTIVE.equals(row.getStatus())) {
            throw new ServiceException(404, "技能未启用: " + skillName);
        }
        String relative = row.getFilePath();
        if (relative != null && !relative.isBlank()) {
            return SkillFileStore.readByRelativePath(relative);
        }
        // 路径缺失时回退约定路径（兼容旧数据）
        if (SkillFileStore.SOURCE_USER.equals(row.getSource())) {
            return SkillFileStore.readUserContent(
                    row.getCreateBy() != null ? row.getCreateBy() : userId, skillName);
        }
        return SkillFileStore.readContent(skillName);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String loadSkillPackageFile(String name, String relativePath) {
        String skillName = SkillFileStore.validateSkillName(name);
        String userId = SkillUserContext.currentUserId();
        AiSkillPackage row = skillPackageMapper.selectVisibleByName(skillName, userId);
        if (row == null) {
            throw new ServiceException(404, "技能不存在: " + skillName);
        }
        if (SkillFileStore.STATUS_INACTIVE.equals(row.getStatus())) {
            throw new ServiceException(404, "技能未启用: " + skillName);
        }
        Path packageRoot = resolvePackageRoot(row, skillName, userId);
        return SkillFileStore.readPackageRelative(
                packageRoot, relativePath, Config.SKILL_PACKAGE_FILE_MAX_BYTES);
    }

    /**
     * 解析技能包根目录（含 SKILL.md 的目录）。
     */
    private Path resolvePackageRoot(AiSkillPackage row, String skillName, String userId) {
        String relative = row.getFilePath();
        if (relative != null && !relative.isBlank()) {
            String normalized = relative.trim().replace('\\', '/');
            if (normalized.startsWith("/") || normalized.contains("..")) {
                throw new ServiceException("技能路径非法: " + relative);
            }
            Path root = SkillFileStore.skillsRoot();
            Path skillMd = root.resolve(normalized).normalize();
            if (!skillMd.startsWith(root)) {
                throw new ServiceException("技能路径非法: " + relative);
            }
            Path parent = skillMd.getParent();
            if (parent == null) {
                throw new ServiceException("技能包根目录非法: " + relative);
            }
            return parent;
        }
        if (SkillFileStore.SOURCE_USER.equals(row.getSource())) {
            String owner = row.getCreateBy() != null ? row.getCreateBy() : userId;
            return SkillFileStore.userSkillDir(owner, skillName);
        }
        return SkillFileStore.skillDir(skillName);
    }

    /**
     * {@inheritDoc}
     * <p>
     * 仅系统内置：目录扫描 + DB 中 {@code source=system}；不包含用户个人创建（source=user）。
     */
    @Override
    public Map<String, Object> listAdminSkills(String status) {
        Map<String, SkillAdminItemVO> merged = new LinkedHashMap<>();

        for (ScannedSkill scanned : SkillFileStore.scanDirectory()) {
            SkillAdminItemVO item = toAdminItemFromScan(scanned, SkillFileStore.SOURCE_SYSTEM);
            applyAdminDbStatus(item);
            merged.put(item.getName(), item);
        }

        // 叠加 DB 内置元数据（启停等）；source=system 在 SQL 侧过滤
        for (AiSkillPackage row : skillPackageMapper.selectAll(status, SkillFileStore.SOURCE_SYSTEM)) {
            SkillAdminItemVO item = toAdminItemFromDb(row);
            merged.put(item.getName(), item);
        }

        List<SkillAdminItemVO> skills = merged.values().stream()
            .filter(item -> status == null || status.isBlank() || status.equals(item.getStatus()))
            .sorted(Comparator.comparing(SkillAdminItemVO::getName, String.CASE_INSENSITIVE_ORDER))
            .toList();

        Map<String, Object> data = new HashMap<>();
        data.put("skills", skills);
        return data;
    }

    /**
     * {@inheritDoc}
     * <p>
     * 仅同步 DB 元数据，不预加载引擎；供管理后台「重载」按钮使用。
     */
    @Override
    @Transactional
    public void reloadFromDirectory() {
        for (ScannedSkill scanned : SkillFileStore.scanDirectory()) {
            upsertPackageFromScan(scanned, SkillFileStore.SOURCE_SYSTEM, SkillFileStore.SYSTEM_OWNER);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public void deleteSkill(String name) {
        String skillName = SkillFileStore.validateSkillName(name);
        String userId = SkillUserContext.currentUserId();
        if (findScanned(skillName) != null) {
            throw new ServiceException("系统内置技能不可删除");
        }
        AiSkillPackage existing = skillPackageMapper.selectByNameAndCreateBy(skillName, userId);
        if (existing == null || !SkillFileStore.SOURCE_USER.equals(existing.getSource())) {
            throw new ServiceException(404, "技能不存在或无权删除: " + skillName);
        }
        SkillFileStore.deleteUserSkillDir(userId, skillName);
        skillPackageMapper.deleteByNameAndCreateBy(skillName, userId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public void toggleSkill(String name, String action) {
        String skillName = SkillFileStore.validateSkillName(name);
        boolean enable = "enable".equalsIgnoreCase(action);
        boolean disable = "disable".equalsIgnoreCase(action);
        if (!enable && !disable) {
            throw new ServiceException("action 必须为 enable 或 disable");
        }

        AiSkillPackage row = skillPackageMapper.selectByNameAndCreateBy(skillName, SkillFileStore.SYSTEM_OWNER);
        // 仅文件系统存在的内置技能：先 upsert 再改状态
        if (row == null) {
            ScannedSkill scanned = findScanned(skillName);
            if (scanned == null) {
                throw new ServiceException(404, "技能不存在: " + skillName);
            }
            row = upsertPackageFromScan(scanned, SkillFileStore.SOURCE_SYSTEM, SkillFileStore.SYSTEM_OWNER);
        }
        row.setStatus(enable ? SkillFileStore.STATUS_ACTIVE : SkillFileStore.STATUS_INACTIVE);
        skillPackageMapper.updateByNameAndCreateBy(row);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public String importAdminSkill(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new ServiceException("上传文件不能为空");
        }
        String filename = file.getOriginalFilename() == null ? "skill.md" : file.getOriginalFilename();
        return importSkillBytes(file.getBytes(), filename, SkillUserContext.currentUserId(), true);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public Map<String, Object> importUserSkill(byte[] data, String filename) throws IOException {
        if (data == null || data.length == 0) {
            throw new ServiceException("上传内容不能为空");
        }
        String safeName = filename == null ? "skill.md" : filename;
        String skillName = importSkillBytes(data, safeName, SkillUserContext.currentUserId(), false);
        ensureUserSkillAdded(skillName);
        Map<String, Object> result = new HashMap<>();
        result.put("name", skillName);
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> getSkillContent(String name) {
        Map<String, Object> data = new HashMap<>();
        data.put("content", loadSkillBody(name));
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public void toggleUserCreatedSkill(String name, String action) {
        String skillName = SkillFileStore.validateSkillName(name);
        boolean enable = "enable".equalsIgnoreCase(action);
        boolean disable = "disable".equalsIgnoreCase(action);
        if (!enable && !disable) {
            throw new ServiceException("action 必须为 enable 或 disable");
        }
        String userId = SkillUserContext.currentUserId();
        AiSkillPackage row = skillPackageMapper.selectByNameAndCreateBy(skillName, userId);
        if (row == null || !SkillFileStore.SOURCE_USER.equals(row.getSource())) {
            throw new ServiceException(404, "技能不存在或无权操作: " + skillName);
        }
        row.setStatus(enable ? SkillFileStore.STATUS_ACTIVE : SkillFileStore.STATUS_INACTIVE);
        skillPackageMapper.updateByNameAndCreateBy(row);
    }

    /**
     * {@inheritDoc}
     * <p>
     * 先写文件再写 DB；若 DB 失败且为新建文件，则删除目录回滚。
     */
    @Override
    @Transactional
    public void saveSkill(String name, String content) {
        String skillName = SkillFileStore.validateSkillName(name);
        if (content == null) {
            throw new ServiceException("技能内容不能为空");
        }
        String userId = SkillUserContext.currentUserId();
        boolean createdFile = !Files.isRegularFile(SkillFileStore.userSkillFile(userId, skillName));
        try {
            SkillFileStore.writeUserContent(userId, skillName, content);

            Map<String, String> meta = SkillFrontmatterParser.parse(content);
            AiSkillPackage row = new AiSkillPackage();
            row.setSkillName(meta.getOrDefault("name", skillName));
            row.setDescription(firstLine(meta.get("description")));
            row.setVersion("1.0.0");
            row.setFilePath(relativeUserFilePath(userId, skillName));
            row.setSource(SkillFileStore.SOURCE_USER);
            row.setCreateBy(userId);
            row.setAuthor(userId);
            row.setStatus(SkillFileStore.STATUS_ACTIVE);
            upsertPackage(row);
            ensureUserSkillAdded(skillName);
        } catch (RuntimeException e) {
            if (createdFile) {
                SkillFileStore.deleteUserSkillDir(userId, skillName);
            }
            throw e;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void exportZip(OutputStream outputStream) throws IOException {
        Path root = SkillFileStore.skillsRoot();
        if (!Files.isDirectory(root)) {
            throw new ServiceException(404, "技能目录不存在");
        }
        try (ZipOutputStream zos = new ZipOutputStream(outputStream)) {
            zipTree(zos, root, root);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void exportUserCreatedZip(OutputStream outputStream) throws IOException {
        String userId = SkillUserContext.currentUserId();
        List<AiSkillPackage> rows = skillPackageMapper.selectByCreateBy(userId);
        if (rows.isEmpty()) {
            throw new ServiceException("暂无可导出的技能，请先导入或创建");
        }
        Path root = SkillFileStore.skillsRoot();
        try (ZipOutputStream zos = new ZipOutputStream(outputStream)) {
            boolean hasFile = false;
            for (AiSkillPackage row : rows) {
                Path skillDir = SkillFileStore.userSkillDir(row.getCreateBy(), row.getSkillName());
                if (!Files.isDirectory(skillDir)) {
                    continue;
                }
                hasFile = true;
                zipSkillDirForExport(zos, skillDir, row.getSkillName());
            }
            if (!hasFile) {
                throw new ServiceException("暂无可导出的技能文件");
            }
        }
    }

    /**
     * 导出单个技能目录，zip 内路径为 {@code {skillName}/...}，不含 users/userId。
     */
    private void zipSkillDirForExport(ZipOutputStream zos, Path skillDir, String skillName) throws IOException {
        try (var walk = Files.walk(skillDir)) {
            walk.filter(Files::isRegularFile)
                .filter(path -> path.getFileName().toString().equalsIgnoreCase(SkillFileStore.SKILL_FILE_NAME)
                    || !path.toString().contains("__MACOSX"))
                .forEach(path -> {
                    try {
                        String inner = skillDir.relativize(path).toString().replace('\\', '/');
                        String entryName = skillName + "/" + inner;
                        zos.putNextEntry(new ZipEntry(entryName));
                        zos.write(Files.readAllBytes(path));
                        zos.closeEntry();
                    } catch (IOException e) {
                        throw new ServiceException("导出技能失败: " + e.getMessage());
                    }
                });
        }
    }

    /**
     * 将目录下文件写入 zip，条目路径相对技能根目录。
     */
    private void zipTree(ZipOutputStream zos, Path root, Path dir) throws IOException {
        try (var walk = Files.walk(dir)) {
            walk.filter(Files::isRegularFile)
                .filter(path -> path.getFileName().toString().equalsIgnoreCase(SkillFileStore.SKILL_FILE_NAME)
                    || !path.toString().contains("__MACOSX"))
                .forEach(path -> {
                    try {
                        String entryName = root.relativize(path).toString().replace('\\', '/');
                        zos.putNextEntry(new ZipEntry(entryName));
                        zos.write(Files.readAllBytes(path));
                        zos.closeEntry();
                    } catch (IOException e) {
                        throw new ServiceException("导出技能失败: " + e.getMessage());
                    }
                });
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> listUserSkills() {
        String userId = SkillUserContext.currentUserId();
        List<UserSkillItemVO> skills = new ArrayList<>();
        for (AiUserSkill row : userSkillMapper.selectActiveByUserId(userId)) {
            skills.add(new UserSkillItemVO(row.getSkillName()));
        }
        Map<String, Object> data = new HashMap<>();
        data.put("skills", skills);
        return data;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public void updateUserSkill(String skillName, String action) {
        String name = SkillFileStore.validateSkillName(skillName);
        if (!"add".equalsIgnoreCase(action) && !"remove".equalsIgnoreCase(action)) {
            throw new ServiceException("action 必须为 add 或 remove");
        }
        if (!skillExists(name)) {
            throw new ServiceException(404, "技能不存在: " + name);
        }
        String userId = SkillUserContext.currentUserId();
        AiUserSkill existing = userSkillMapper.selectByUserAndName(userId, name);
        if ("add".equalsIgnoreCase(action)) {
            if (existing != null) {
                if ("0".equals(existing.getDelFlag())) {
                    return;
                }
                // 曾经移除过：恢复软删记录
                userSkillMapper.updateDelFlag(existing.getId(), "0", userId);
                return;
            }
            AiUserSkill row = new AiUserSkill();
            row.setId(UUID.randomUUID().toString());
            row.setUserId(userId);
            row.setSkillName(name);
            row.setStatus(SkillFileStore.STATUS_ACTIVE);
            row.setCreateBy(userId);
            row.setUpdateBy(userId);
            row.setDelFlag("0");
            userSkillMapper.insert(row);
            return;
        }
        if (existing != null && "0".equals(existing.getDelFlag())) {
            userSkillMapper.updateDelFlag(existing.getId(), "1", userId);
        }
    }

    /**
     * 按扩展名分发到 md 或 zip 导入。
     */
    private String importSkillBytes(byte[] data, String filename, String userId, boolean adminImport) throws IOException {
        String lower = filename.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".zip")) {
            return importFromZip(data, userId, adminImport);
        }
        if (lower.endsWith(".md") || lower.endsWith(".skill")) {
            return importFromMarkdown(data, filename, userId, adminImport);
        }
        throw new ServiceException("仅支持 .md / .zip 文件");
    }

    /**
     * 从单文件 markdown 导入：写文件 + upsert DB。
     */
    private String importFromMarkdown(byte[] data, String filename, String userId, boolean adminImport) {
        String content = new String(data, StandardCharsets.UTF_8);
        Map<String, String> meta = SkillFrontmatterParser.parse(content);
        String skillName = meta.get("name");
        if (skillName == null || skillName.isBlank()) {
            String base = filename;
            int dot = base.lastIndexOf('.');
            if (dot > 0) {
                base = base.substring(0, dot);
            }
            skillName = base;
        }
        skillName = SkillFileStore.validateSkillName(skillName);
        boolean createdFile = false;
        try {
            AiSkillPackage row = new AiSkillPackage();
            row.setSkillName(skillName);
            row.setDescription(firstLine(meta.get("description")));
            row.setVersion("1.0.0");
            row.setStatus(SkillFileStore.STATUS_ACTIVE);
            if (adminImport) {
                createdFile = !Files.isRegularFile(SkillFileStore.skillFile(skillName));
                SkillFileStore.writeContent(skillName, content);
                row.setFilePath(relativeSystemFilePath(skillName));
                row.setSource(SkillFileStore.SOURCE_SYSTEM);
                row.setCreateBy(SkillFileStore.SYSTEM_OWNER);
                row.setAuthor("admin");
            } else {
                createdFile = !Files.isRegularFile(SkillFileStore.userSkillFile(userId, skillName));
                SkillFileStore.writeUserContent(userId, skillName, content);
                row.setFilePath(relativeUserFilePath(userId, skillName));
                row.setSource(SkillFileStore.SOURCE_USER);
                row.setCreateBy(userId);
                row.setAuthor(userId);
            }
            upsertPackage(row);
            if (!adminImport) {
                ensureUserSkillAdded(skillName);
            }
            return skillName;
        } catch (RuntimeException e) {
            if (adminImport) {
                if (createdFile) {
                    SkillFileStore.deleteSkillDir(skillName);
                }
            } else if (createdFile) {
                SkillFileStore.deleteUserSkillDir(userId, skillName);
            }
            throw e;
        }
    }

    /**
     * 从 zip 提取完整技能包（SKILL.md + 同包内其它文件）并逐个导入。
     */
    private String importFromZip(byte[] data, String userId, boolean adminImport) throws IOException {
        Map<String, byte[]> allFiles = new LinkedHashMap<>();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(data))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }
                String entryName = entry.getName().replace('\\', '/');
                if (entryName.contains("..") || entryName.startsWith("/")
                        || entryName.contains("__MACOSX")
                        || entryName.endsWith(".DS_Store")) {
                    continue;
                }
                allFiles.put(entryName, zis.readAllBytes());
            }
        }
        List<String> skillMdEntries = new ArrayList<>();
        for (String entryName : allFiles.keySet()) {
            if (entryName.endsWith("/" + SkillFileStore.SKILL_FILE_NAME)
                    || entryName.equalsIgnoreCase(SkillFileStore.SKILL_FILE_NAME)) {
                skillMdEntries.add(entryName);
            }
        }
        if (skillMdEntries.isEmpty()) {
            throw new ServiceException("ZIP 中未找到 SKILL.md");
        }
        List<String> packageRoots = new ArrayList<>();
        for (String skillMdEntry : skillMdEntries) {
            packageRoots.add(SkillFileStore.zipPackageRootPrefix(skillMdEntry));
        }
        String importedName = null;
        for (String skillMdEntry : skillMdEntries) {
            String zipRoot = SkillFileStore.zipPackageRootPrefix(skillMdEntry);
            byte[] skillMdBytes = allFiles.get(skillMdEntry);
            String content = new String(skillMdBytes, StandardCharsets.UTF_8);
            Map<String, String> meta = SkillFrontmatterParser.parse(content);
            String skillName = meta.get("name");
            if (skillName == null || skillName.isBlank()) {
                skillName = deriveSkillNameFromZipEntry(skillMdEntry);
            }
            skillName = SkillFileStore.validateSkillName(skillName);

            Path packageRoot = adminImport
                    ? SkillFileStore.skillDir(skillName)
                    : SkillFileStore.userSkillDir(userId, skillName);
            boolean createdDir = !Files.isDirectory(packageRoot);
            try {
                for (Map.Entry<String, byte[]> fileEntry : allFiles.entrySet()) {
                    String entryName = fileEntry.getKey();
                    if (!SkillFileStore.zipEntryBelongsToPackage(entryName, zipRoot, packageRoots)) {
                        continue;
                    }
                    String relative = zipRoot.isEmpty()
                            ? entryName
                            : entryName.substring(zipRoot.length());
                    if (relative.isBlank()) {
                        continue;
                    }
                    SkillFileStore.writePackageRelative(packageRoot, relative, fileEntry.getValue());
                }
                // 确保 SKILL.md 已写入（zip 内名大小写可能为 skill.md）
                if (!Files.isRegularFile(packageRoot.resolve(SkillFileStore.SKILL_FILE_NAME))) {
                    SkillFileStore.writePackageRelative(
                            packageRoot, SkillFileStore.SKILL_FILE_NAME, skillMdBytes);
                }

                AiSkillPackage row = new AiSkillPackage();
                row.setSkillName(skillName);
                row.setDescription(firstLine(meta.get("description")));
                row.setVersion("1.0.0");
                row.setStatus(SkillFileStore.STATUS_ACTIVE);
                if (adminImport) {
                    row.setFilePath(relativeSystemFilePath(skillName));
                    row.setSource(SkillFileStore.SOURCE_SYSTEM);
                    row.setCreateBy(SkillFileStore.SYSTEM_OWNER);
                    row.setAuthor("admin");
                } else {
                    row.setFilePath(relativeUserFilePath(userId, skillName));
                    row.setSource(SkillFileStore.SOURCE_USER);
                    row.setCreateBy(userId);
                    row.setAuthor(userId);
                }
                upsertPackage(row);
                if (!adminImport) {
                    ensureUserSkillAdded(skillName);
                }
                importedName = skillName;
            } catch (RuntimeException e) {
                if (createdDir) {
                    if (adminImport) {
                        SkillFileStore.deleteSkillDir(skillName);
                    } else {
                        SkillFileStore.deleteUserSkillDir(userId, skillName);
                    }
                }
                throw e;
            }
        }
        return importedName;
    }

    /**
     * 从 zip 内路径推导技能目录名，如 {@code foo/SKILL.md} → {@code foo}。
     */
    private String deriveSkillNameFromZipEntry(String entryName) {
        String normalized = entryName.replace('\\', '/');
        int slash = normalized.lastIndexOf('/');
        if (slash > 0) {
            return normalized.substring(0, slash);
        }
        return normalized.replace(".md", "").replace(".skill", "");
    }

    /**
     * 判断技能是否存在（文件或 DB 任一即可）。
     */
    private boolean skillExists(String skillName) {
        String userId = SkillUserContext.currentUserId();
        if (Files.isRegularFile(SkillFileStore.skillFile(skillName))) {
            return true;
        }
        if (Files.isRegularFile(SkillFileStore.userSkillFile(userId, skillName))) {
            return true;
        }
        if (skillPackageMapper.selectByNameAndCreateBy(skillName, userId) != null) {
            return true;
        }
        if (skillPackageMapper.selectByNameAndCreateBy(skillName, SkillFileStore.SYSTEM_OWNER) != null) {
            return true;
        }
        return findScanned(skillName) != null;
    }

    /**
     * 将技能加入当前用户「我的技能」。
     */
    private void ensureUserSkillAdded(String skillName) {
        updateUserSkill(skillName, "add");
    }

    /**
     * 在目录扫描结果中按名查找。
     */
    private ScannedSkill findScanned(String skillName) {
        for (ScannedSkill scanned : SkillFileStore.scanDirectory()) {
            if (skillName.equals(scanned.getSkillName())) {
                return scanned;
            }
        }
        return null;
    }

    /**
     * 将扫描结果写入 DB（reload / toggle 前置）。
     */
    private AiSkillPackage upsertPackageFromScan(ScannedSkill scanned, String source, String createBy) {
        String owner = createBy != null && !createBy.isBlank() ? createBy : SkillFileStore.SYSTEM_OWNER;
        AiSkillPackage row = new AiSkillPackage();
        row.setSkillName(scanned.getSkillName());
        row.setDescription(scanned.getDescription());
        row.setVersion("1.0.0");
        row.setAuthor(source);
        row.setFilePath(scanned.getFilePath());
        row.setSource(source);
        row.setCreateBy(owner);
        row.setStatus(SkillFileStore.STATUS_ACTIVE);
        AiSkillPackage existing = skillPackageMapper.selectByNameAndCreateBy(scanned.getSkillName(), owner);
        if (existing != null && existing.getStatus() != null && !existing.getStatus().isBlank()) {
            row.setStatus(existing.getStatus());
        }
        upsertPackage(row);
        return row;
    }

    /**
     * 按技能名 + 归属用户插入或更新。
     */
    private void upsertPackage(AiSkillPackage row) {
        String owner = resolvePackageOwner(row);
        row.setCreateBy(owner);
        AiSkillPackage existing = skillPackageMapper.selectByNameAndCreateBy(row.getSkillName(), owner);
        if (existing == null) {
            skillPackageMapper.insert(row);
        } else {
            if (SkillFileStore.SOURCE_SYSTEM.equals(existing.getSource())) {
                row.setSource(SkillFileStore.SOURCE_SYSTEM);
            }
            skillPackageMapper.updateByNameAndCreateBy(row);
        }
    }

    private String resolvePackageOwner(AiSkillPackage row) {
        if (SkillFileStore.SOURCE_SYSTEM.equals(row.getSource())) {
            return SkillFileStore.SYSTEM_OWNER;
        }
        if (row.getCreateBy() != null && !row.getCreateBy().isBlank()) {
            return row.getCreateBy();
        }
        return SkillUserContext.currentUserId();
    }

    private String relativeUserFilePath(String userId, String skillName) {
        return SkillFileStore.skillsRoot()
            .relativize(SkillFileStore.userSkillFile(userId, skillName))
            .toString().replace('\\', '/');
    }

    private String relativeSystemFilePath(String skillName) {
        return SkillFileStore.skillsRoot()
            .relativize(SkillFileStore.skillFile(skillName))
            .toString().replace('\\', '/');
    }

    /**
     * 用 DB 中的 status 覆盖市场项默认值。
     */
    private void applyDbStatus(SkillMarketItemVO item) {
        AiSkillPackage row = skillPackageMapper.selectByNameAndCreateBy(item.getName(), SkillFileStore.SYSTEM_OWNER);
        if (row != null && row.getStatus() != null) {
            item.setStatus(row.getStatus());
        }
    }

    /**
     * 用 DB 中的 status 覆盖管理项默认值。
     */
    private void applyAdminDbStatus(SkillAdminItemVO item) {
        AiSkillPackage row = skillPackageMapper.selectByNameAndCreateBy(item.getName(), SkillFileStore.SYSTEM_OWNER);
        if (row != null && row.getStatus() != null) {
            item.setStatus(row.getStatus());
        }
    }

    /**
     * 扫描结果 → 市场 VO（system）。
     */
    private SkillMarketItemVO toMarketItemFromScan(ScannedSkill scanned, String source) {
        SkillMarketItemVO item = new SkillMarketItemVO();
        item.setName(scanned.getSkillName());
        item.setNameCn(scanned.getNameCn());
        item.setDescription(scanned.getDescription());
        item.setStatus(SkillFileStore.STATUS_ACTIVE);
        item.setSource(source);
        item.setVersion("1.0.0");
        item.setAuthor("官方");
        return item;
    }

    /**
     * DB 行 → 市场/技能仓库 VO。
     * nameCn 不在表字段里，需从 SKILL.md frontmatter 的 name-cn 补上；
     * 用户技能、系统技能都要补，否则仓库列表只会显示英文 name。
     */
    private SkillMarketItemVO toMarketItemFromDb(AiSkillPackage row) {
        SkillMarketItemVO item = new SkillMarketItemVO();
        item.setName(row.getSkillName());
        item.setDescription(row.getDescription());
        item.setStatus(row.getStatus() == null ? SkillFileStore.STATUS_ACTIVE : row.getStatus());
        item.setSource(row.getSource());
        item.setVersion(row.getVersion() == null ? "1.0.0" : row.getVersion());
        item.setAuthor(row.getAuthor());
        // 与 toAdminItemFromDb 对齐：user / system 都从文件读 name-cn
        if (SkillFileStore.SOURCE_USER.equals(row.getSource()) && row.getCreateBy() != null) {
            if (Files.isRegularFile(SkillFileStore.userSkillFile(row.getCreateBy(), row.getSkillName()))
                || Files.isRegularFile(SkillFileStore.skillFile(row.getSkillName()))) {
                Map<String, String> meta = SkillFrontmatterParser.parse(
                    SkillFileStore.readUserContent(row.getCreateBy(), row.getSkillName()));
                item.setNameCn(meta.get("name-cn"));
                if (item.getDescription() == null || item.getDescription().isBlank()) {
                    item.setDescription(firstLine(meta.get("description")));
                }
            }
        } else if (Files.isRegularFile(SkillFileStore.skillFile(row.getSkillName()))) {
            Map<String, String> meta = SkillFrontmatterParser.parse(
                SkillFileStore.readContent(row.getSkillName()));
            item.setNameCn(meta.get("name-cn"));
            if (item.getDescription() == null || item.getDescription().isBlank()) {
                item.setDescription(firstLine(meta.get("description")));
            }
        }
        return item;
    }

    /**
     * 扫描结果 → 管理 VO。
     */
    private SkillAdminItemVO toAdminItemFromScan(ScannedSkill scanned, String source) {
        SkillAdminItemVO item = new SkillAdminItemVO();
        item.setName(scanned.getSkillName());
        item.setNameCn(scanned.getNameCn());
        item.setDescription(scanned.getDescription());
        item.setStatus(SkillFileStore.STATUS_ACTIVE);
        item.setSource(source);
        return item;
    }

    /**
     * DB 行 → 管理 VO。
     */
    private SkillAdminItemVO toAdminItemFromDb(AiSkillPackage row) {
        SkillAdminItemVO item = new SkillAdminItemVO();
        item.setName(row.getSkillName());
        item.setDescription(row.getDescription());
        item.setStatus(row.getStatus() == null ? SkillFileStore.STATUS_ACTIVE : row.getStatus());
        item.setSource(row.getSource());
        if (SkillFileStore.SOURCE_USER.equals(row.getSource()) && row.getCreateBy() != null) {
            if (Files.isRegularFile(SkillFileStore.userSkillFile(row.getCreateBy(), row.getSkillName()))
                || Files.isRegularFile(SkillFileStore.skillFile(row.getSkillName()))) {
                Map<String, String> meta = SkillFrontmatterParser.parse(
                    SkillFileStore.readUserContent(row.getCreateBy(), row.getSkillName()));
                item.setNameCn(meta.get("name-cn"));
            }
        } else if (Files.isRegularFile(SkillFileStore.skillFile(row.getSkillName()))) {
            Map<String, String> meta = SkillFrontmatterParser.parse(
                SkillFileStore.readContent(row.getSkillName()));
            item.setNameCn(meta.get("name-cn"));
        }
        return item;
    }

    /**
     * 描述字段取首行，用于列表展示。
     */
    private String firstLine(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        int idx = text.indexOf('\n');
        return idx >= 0 ? text.substring(0, idx).trim() : text.trim();
    }
}
