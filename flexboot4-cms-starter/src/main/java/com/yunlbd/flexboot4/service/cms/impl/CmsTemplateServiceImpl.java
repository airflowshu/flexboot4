package com.yunlbd.flexboot4.service.cms.impl;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.yunlbd.flexboot4.common.exception.BusinessException;
import com.yunlbd.flexboot4.config.CmsRenderProperties;
import com.yunlbd.flexboot4.config.CmsTemplateProperties;
import com.yunlbd.flexboot4.entity.cms.CmsSite;
import com.yunlbd.flexboot4.entity.cms.CmsTemplatePublishRecord;
import com.yunlbd.flexboot4.service.cms.CmsSitePublishService;
import com.yunlbd.flexboot4.service.cms.CmsSiteService;
import com.yunlbd.flexboot4.service.cms.CmsTemplatePublishRecordService;
import com.yunlbd.flexboot4.service.cms.CmsTemplateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Slf4j
@Service
@RequiredArgsConstructor
public class CmsTemplateServiceImpl implements CmsTemplateService {

    private static final DateTimeFormatter PUBLISH_NAME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final String LOCAL_UPLOAD_PREFIX = "http://localhost:8080/uploads/";
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".html", ".css", ".js", ".svg", ".json");
    private static final Set<String> PROTECTED_FILES = Set.of("index.html", "fragments/layout.html");
    private static final Pattern THEME_CODE_PATTERN = Pattern.compile("^[a-zA-Z0-9][a-zA-Z0-9_-]{0,49}$");
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final CmsTemplateProperties cmsTemplateProperties;
    private final CmsRenderProperties cmsRenderProperties;
    private final CmsTemplatePublishRecordService publishRecordService;
    private final ObjectProvider<CmsSitePublishService> sitePublishServiceProvider;
    private final ObjectProvider<CmsSiteService> siteServiceProvider;

    @Override
    public List<ThemeSummary> listThemes() {
        ensureAllBuiltinThemesIfAvailable();
        String activeCode = resolveTargetThemeCode(null);

        Map<String, Path> themeDirs = new LinkedHashMap<>();
        for (String builtin : CmsSitePublishService.BUILTIN_THEMES) {
            Path dir = CmsSitePublishServiceImpl.resolveThemeDir(cmsTemplateProperties, builtin);
            if (Files.isDirectory(dir)) {
                themeDirs.put(builtin, dir);
            }
        }

        Path themesBase = CmsSitePublishServiceImpl.resolveThemesBaseDir(cmsTemplateProperties);
        if (Files.isDirectory(themesBase)) {
            try (Stream<Path> children = Files.list(themesBase)) {
                children.filter(Files::isDirectory)
                        .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)))
                        .forEach(dir -> {
                            String code = dir.getFileName().toString();
                            if (code.startsWith(".") || !THEME_CODE_PATTERN.matcher(code).matches()) {
                                return;
                            }
                            if (themeDirs.containsKey(code)) {
                                return;
                            }
                            if (Files.exists(dir.resolve("theme.json")) || hasEditableFiles(dir)) {
                                themeDirs.put(code, dir);
                            }
                        });
            } catch (IOException e) {
                log.warn("扫描多主题目录失败: {}", e.getMessage());
            }
        }

        List<ThemeSummary> result = new ArrayList<>();
        for (Map.Entry<String, Path> entry : themeDirs.entrySet()) {
            result.add(buildThemeSummary(entry.getKey(), entry.getValue(), activeCode));
        }
        result.sort(Comparator
                .comparing((ThemeSummary t) -> !t.active())
                .thenComparing(t -> !t.builtin())
                .thenComparingInt(t -> builtinOrderIndex(t.code()))
                .thenComparing(t -> t.code().toLowerCase(Locale.ROOT)));
        return result;
    }

    @Override
    public ThemeSummary createTheme(String code, String name, String description, String sourceTheme) {
        if (!StringUtils.hasText(code)) {
            throw new BusinessException(400, "主题编码不能为空");
        }
        String targetCode = code.trim();
        if (!THEME_CODE_PATTERN.matcher(targetCode).matches()) {
            throw new BusinessException(400, "主题编码仅支持字母、数字、中划线和下划线（1~50位）");
        }
        if (CmsSitePublishService.BUILTIN_THEMES.contains(targetCode)) {
            throw new BusinessException(400, "不能使用内置主题编码: " + targetCode);
        }

        Path targetDir = CmsSitePublishServiceImpl.resolveThemeDir(cmsTemplateProperties, targetCode);
        if (Files.exists(targetDir)) {
            throw new BusinessException(400, "主题已存在: " + targetCode);
        }

        String sourceCode = StringUtils.hasText(sourceTheme) ? sourceTheme.trim() : resolveTargetThemeCode(null);
        ensureThemeInitializedIfAvailable(sourceCode);
        Path sourceDir = CmsSitePublishServiceImpl.resolveThemeDir(cmsTemplateProperties, sourceCode);
        ensureDirectory(sourceDir, "来源主题目录不存在");

        copyDirectory(sourceDir, targetDir);

        ThemeMeta sourceMeta = readThemeMetadata(sourceCode, sourceDir);
        ThemeMeta newMeta = new ThemeMeta(
                targetCode,
                StringUtils.hasText(name) ? name.trim() : targetCode,
                description != null ? description.trim() : sourceMeta.description(),
                StringUtils.hasText(sourceMeta.accentColor()) ? sourceMeta.accentColor() : "#2563eb",
                StringUtils.hasText(sourceMeta.surfaceColor()) ? sourceMeta.surfaceColor() : "#f8fafc",
                sourceMeta.darkDefault(),
                sourceMeta.tags() != null && !sourceMeta.tags().isEmpty() ? sourceMeta.tags() : List.of("自定义主题"),
                "Custom"
        );
        try {
            String json = OBJECT_MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(newMeta);
            Files.writeString(targetDir.resolve("theme.json"), json, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("写入主题元数据失败: " + targetCode, e);
        }

        return buildThemeSummary(targetCode, targetDir, resolveTargetThemeCode(null));
    }

    @Override
    public boolean deleteTheme(String themeCode) {
        if (!StringUtils.hasText(themeCode)) {
            throw new BusinessException(400, "主题编码不能为空");
        }
        String targetCode = themeCode.trim();
        if (!THEME_CODE_PATTERN.matcher(targetCode).matches()) {
            throw new BusinessException(400, "非法主题编码: " + themeCode);
        }
        if (CmsSitePublishService.BUILTIN_THEMES.contains(targetCode)) {
            throw new BusinessException(400, "内置主题不允许删除: " + targetCode);
        }
        if (targetCode.equals(resolveTargetThemeCode(null))) {
            throw new BusinessException(400, "当前正在启用的主题不允许删除，请先切换至其他主题");
        }
        Path targetDir = CmsSitePublishServiceImpl.resolveThemeDir(cmsTemplateProperties, targetCode);
        if (Files.notExists(targetDir) || !Files.isDirectory(targetDir)) {
            throw new BusinessException(404, "主题不存在: " + targetCode);
        }
        deleteIfExists(targetDir);
        return true;
    }

    @Override
    public PublishResult activateTheme(String themeCode, boolean republish) {
        if (!StringUtils.hasText(themeCode)) {
            throw new BusinessException(400, "主题编码不能为空");
        }
        String targetCode = themeCode.trim();
        if (!THEME_CODE_PATTERN.matcher(targetCode).matches()) {
            throw new BusinessException(400, "非法主题编码: " + themeCode);
        }
        ensureThemeInitializedIfAvailable(targetCode);
        Path targetDir = CmsSitePublishServiceImpl.resolveThemeDir(cmsTemplateProperties, targetCode);
        if (Files.notExists(targetDir) || !Files.isDirectory(targetDir)) {
            throw new BusinessException(404, "主题不存在: " + targetCode);
        }
        CmsSiteService siteService = siteServiceProvider != null ? siteServiceProvider.getIfAvailable() : null;
        if (siteService == null) {
            throw new BusinessException(500, "站点配置服务未启用，无法切换主题");
        }
        siteService.updateActiveTheme(targetCode);
        if (republish) {
            return publishCurrentTemplate("SITE_BUILD", targetCode);
        }
        return null;
    }

    @Override
    public List<TemplateTreeNode> getTemplateTree() {
        return getTemplateTree(null);
    }

    @Override
    public List<TemplateTreeNode> getTemplateTree(String themeCode) {
        String effectiveTheme = resolveTargetThemeCode(themeCode);
        ensureThemeInitializedIfAvailable(effectiveTheme);
        Path root = resolveThemeDir(effectiveTheme);
        ensureDirectory(root, "模板根目录不存在");
        return listTree(root, root);
    }

    @Override
    public TemplateFileDetail getTemplateFile(String relativePath) {
        return getTemplateFile(null, relativePath);
    }

    @Override
    public TemplateFileDetail getTemplateFile(String themeCode, String relativePath) {
        String effectiveTheme = resolveTargetThemeCode(themeCode);
        ensureThemeInitializedIfAvailable(effectiveTheme);
        Path root = resolveThemeDir(effectiveTheme);
        Path file = resolveTemplateFile(root, relativePath, true);
        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            String previewHtml = isHtmlFile(file) ? buildPreviewHtml(content) : content;
            return new TemplateFileDetail(
                    toRelativePath(root, file),
                    file.getFileName().toString(),
                    content,
                    previewHtml,
                    Files.size(file),
                    LocalDateTime.ofInstant(Files.getLastModifiedTime(file).toInstant(), java.time.ZoneId.systemDefault()),
                    normalizeAssetBaseUrl(cmsTemplateProperties.getAssetBaseUrl())
            );
        } catch (IOException e) {
            throw new IllegalStateException("读取模板文件失败: " + relativePath, e);
        }
    }

    @Override
    public boolean saveTemplateFile(String relativePath, String content) {
        return saveTemplateFile(null, relativePath, content);
    }

    @Override
    public boolean saveTemplateFile(String themeCode, String relativePath, String content) {
        String effectiveTheme = resolveTargetThemeCode(themeCode);
        Path root = resolveThemeDir(effectiveTheme);
        Path file = resolveTemplateFile(root, relativePath, true);
        try {
            Files.writeString(file, Objects.requireNonNullElse(content, ""), StandardCharsets.UTF_8);
            return true;
        } catch (IOException e) {
            throw new IllegalStateException("保存模板文件失败: " + relativePath, e);
        }
    }

    @Override
    public boolean createTemplateFile(String relativePath, String content) {
        return createTemplateFile(null, relativePath, content);
    }

    @Override
    public boolean createTemplateFile(String themeCode, String relativePath, String content) {
        String effectiveTheme = resolveTargetThemeCode(themeCode);
        ensureThemeInitializedIfAvailable(effectiveTheme);
        Path root = resolveThemeDir(effectiveTheme);
        Path file = resolveTemplateFile(root, relativePath, false);
        if (Files.exists(file)) {
            throw new BusinessException(400, "模板文件已存在: " + relativePath);
        }
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, Objects.requireNonNullElse(content, ""), StandardCharsets.UTF_8);
            return true;
        } catch (IOException e) {
            throw new IllegalStateException("创建模板文件失败: " + relativePath, e);
        }
    }

    @Override
    public boolean deleteTemplateFile(String relativePath) {
        return deleteTemplateFile(null, relativePath);
    }

    @Override
    public boolean deleteTemplateFile(String themeCode, String relativePath) {
        String effectiveTheme = resolveTargetThemeCode(themeCode);
        Path root = resolveThemeDir(effectiveTheme);
        Path file = resolveTemplateFile(root, relativePath, true);
        String rel = toRelativePath(root, file);
        if (PROTECTED_FILES.contains(rel)) {
            throw new BusinessException(400, "核心入口模板不可删除: " + rel);
        }
        try {
            return Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new IllegalStateException("删除模板文件失败: " + relativePath, e);
        }
    }

    @Override
    public boolean resetDefaultTemplates() {
        return resetDefaultTemplates(null);
    }

    @Override
    public boolean resetDefaultTemplates(String themeCode) {
        CmsSitePublishService publishService = sitePublishServiceProvider != null
                ? sitePublishServiceProvider.getIfAvailable()
                : null;
        if (publishService == null) {
            throw new BusinessException(500, "站点发布引擎未启用，无法重置默认模板");
        }
        String effectiveTheme = resolveTargetThemeCode(themeCode);
        publishService.ensureThemeInitialized(effectiveTheme, true);
        return true;
    }

    @Override
    public String previewTemplateWithData(String relativePath, String rawContent, String previewType, String targetId) {
        return previewTemplateWithData(null, relativePath, rawContent, previewType, targetId);
    }

    @Override
    public String previewTemplateWithData(String themeCode, String relativePath, String rawContent, String previewType, String targetId) {
        String effectiveTheme = resolveTargetThemeCode(themeCode);
        CmsSitePublishService publishService = sitePublishServiceProvider != null
                ? sitePublishServiceProvider.getIfAvailable()
                : null;
        if (publishService == null) {
            return buildPreviewHtml(Objects.requireNonNullElse(rawContent, ""));
        }
        return publishService.renderTemplatePreview(effectiveTheme, relativePath, rawContent, previewType, targetId);
    }

    @Override
    public PublishResult publishCurrentTemplate() {
        return publishCurrentTemplate("TEMPLATE_COPY", null);
    }

    @Override
    public PublishResult publishCurrentTemplate(String mode) {
        return publishCurrentTemplate(mode, null);
    }

    @Override
    public PublishResult publishCurrentTemplate(String mode, String themeCode) {
        String effectiveTheme = resolveTargetThemeCode(themeCode);
        String effectiveMode = StringUtils.hasText(mode) ? mode.trim().toUpperCase(Locale.ROOT) : "SITE_BUILD";
        if ("SITE_BUILD".equals(effectiveMode)) {
            CmsSitePublishService publishService = sitePublishServiceProvider != null
                    ? sitePublishServiceProvider.getIfAvailable()
                    : null;
            if (publishService != null) {
                return publishService.publishSite(effectiveTheme);
            }
        }
        return publishTemplateDirectoryCopy(effectiveTheme);
    }

    private PublishResult publishTemplateDirectoryCopy(String effectiveTheme) {
        long startNs = System.nanoTime();
        Path root = resolveThemeDir(effectiveTheme);
        ensureDirectory(root, "模板根目录不存在");

        Path publishRoot = publishRootDir();
        Path publishCurrentDir = publishRoot.resolve("current");
        Path outputRoot = cmsOutputRootDir();
        String publishName = "site-publish-" + LocalDateTime.now().format(PUBLISH_NAME_FORMATTER);
        Path packageDir = resolvePackageDir(publishRoot);
        Path zipFile = packageDir.resolve(publishName + ".zip");

        CmsTemplatePublishRecord record = CmsTemplatePublishRecord.builder()
                .publishName(publishName)
                .publishMode("TEMPLATE_COPY")
                .themeCode(effectiveTheme)
                .templateRootDir(root.toString())
                .publishDir(publishCurrentDir.toString())
                .zipFilePath(zipFile.toString())
                .status("FAILED")
                .fileCount(0)
                .articleCount(0)
                .categoryCount(0)
                .durationMs(0L)
                .build();

        try {
            Files.createDirectories(outputRoot);
            Files.createDirectories(publishRoot);
            Files.createDirectories(packageDir);
            deleteIfExists(publishCurrentDir);
            int fileCount = copyDirectory(root, publishCurrentDir);
            zipDirectory(publishCurrentDir, zipFile);

            String indexRelativeUrl = Files.exists(publishCurrentDir.resolve("index.html"))
                    ? toStaticUrlIfPossible(outputRoot, publishCurrentDir.resolve("index.html"))
                    : null;
            String zipRelativeUrl = toStaticUrlIfPossible(outputRoot, zipFile);
            long durationMs = (System.nanoTime() - startNs) / 1_000_000L;

            record.setStatus("SUCCESS");
            record.setFileCount(fileCount);
            record.setDurationMs(durationMs);
            record.setIndexRelativeUrl(indexRelativeUrl);
            record.setZipRelativeUrl(zipRelativeUrl);
            publishRecordService.save(record);

            return new PublishResult(
                    record.getId(),
                    publishName,
                    record.getStatus(),
                    publishCurrentDir.toString(),
                    indexRelativeUrl,
                    indexRelativeUrl,
                    zipRelativeUrl,
                    zipRelativeUrl,
                    fileCount,
                    null,
                    "TEMPLATE_COPY",
                    0,
                    0,
                    durationMs,
                    effectiveTheme
            );
        } catch (Exception e) {
            deleteIfExists(publishCurrentDir);
            record.setDurationMs((System.nanoTime() - startNs) / 1_000_000L);
            record.setErrorMessage(e.getMessage());
            publishRecordService.save(record);
            throw new IllegalStateException("模板发布失败: " + e.getMessage(), e);
        }
    }

    @Override
    public Page<CmsTemplatePublishRecord> pagePublishHistory(int pageNumber, int pageSize) {
        Page<CmsTemplatePublishRecord> page = new Page<>(pageNumber, pageSize);
        QueryWrapper queryWrapper = QueryWrapper.create().orderBy("create_time", false);
        return publishRecordService.page(page, queryWrapper);
    }

    private void ensureAllBuiltinThemesIfAvailable() {
        if (sitePublishServiceProvider == null) {
            return;
        }
        CmsSitePublishService publishService = sitePublishServiceProvider.getIfAvailable();
        if (publishService != null) {
            publishService.ensureDefaultThemeInitialized(false);
        }
    }

    private void ensureThemeInitializedIfAvailable(String themeCode) {
        if (sitePublishServiceProvider == null) {
            return;
        }
        CmsSitePublishService publishService = sitePublishServiceProvider.getIfAvailable();
        if (publishService != null) {
            publishService.ensureThemeInitialized(themeCode, false);
        }
    }

    private String resolveTargetThemeCode(String requestedTheme) {
        if (StringUtils.hasText(requestedTheme)) {
            String trimmed = requestedTheme.trim();
            if (!THEME_CODE_PATTERN.matcher(trimmed).matches()) {
                throw new IllegalArgumentException("非法主题编码: " + requestedTheme);
            }
            return trimmed;
        }
        if (sitePublishServiceProvider != null) {
            CmsSitePublishService publishService = sitePublishServiceProvider.getIfAvailable();
            if (publishService != null) {
                return publishService.resolveActiveThemeCode();
            }
        }
        if (siteServiceProvider != null) {
            CmsSiteService siteService = siteServiceProvider.getIfAvailable();
            if (siteService != null) {
                CmsSite site = siteService.getOrCreateDefaultSite();
                if (site != null && StringUtils.hasText(site.getActiveTheme())) {
                    return site.getActiveTheme().trim();
                }
            }
        }
        return StringUtils.hasText(cmsTemplateProperties.getDefaultTheme())
                ? cmsTemplateProperties.getDefaultTheme().trim()
                : "default";
    }

    private Path resolveThemeDir(String effectiveTheme) {
        return CmsSitePublishServiceImpl.resolveThemeDir(cmsTemplateProperties, effectiveTheme);
    }

    private ThemeSummary buildThemeSummary(String code, Path dir, String activeCode) {
        ThemeMeta meta = readThemeMetadata(code, dir);
        boolean builtin = CmsSitePublishService.BUILTIN_THEMES.contains(code);
        return new ThemeSummary(
                code,
                StringUtils.hasText(meta.name()) ? meta.name() : code,
                Objects.requireNonNullElse(meta.description(), ""),
                StringUtils.hasText(meta.accentColor()) ? meta.accentColor() : "#2563eb",
                StringUtils.hasText(meta.surfaceColor()) ? meta.surfaceColor() : "#f8fafc",
                meta.darkDefault(),
                meta.tags() != null ? meta.tags() : List.of(),
                Objects.requireNonNullElse(meta.author(), builtin ? "FlexBoot4" : "Custom"),
                builtin,
                code.equals(activeCode),
                countEditableFiles(dir)
        );
    }

    private ThemeMeta readThemeMetadata(String code, Path dir) {
        Path metaFile = dir.resolve("theme.json");
        if (Files.isRegularFile(metaFile)) {
            try {
                ThemeMeta parsed = OBJECT_MAPPER.readValue(Files.readString(metaFile, StandardCharsets.UTF_8), ThemeMeta.class);
                if (parsed != null) {
                    return parsed;
                }
            } catch (Exception e) {
                log.warn("读取主题元数据失败 ({}): {}", metaFile, e.getMessage());
            }
        }
        if (CmsSitePublishService.BUILTIN_THEMES.contains(code)) {
            ClassPathResource cp = new ClassPathResource("cms-themes/" + code + "/theme.json");
            if (cp.exists()) {
                try (InputStream in = cp.getInputStream()) {
                    ThemeMeta parsed = OBJECT_MAPPER.readValue(in, ThemeMeta.class);
                    if (parsed != null) {
                        return parsed;
                    }
                } catch (Exception ignored) {
                }
            }
        }
        return new ThemeMeta(code, code, "", "#2563eb", "#f8fafc", false, List.of(), "");
    }

    private int builtinOrderIndex(String code) {
        int idx = CmsSitePublishService.BUILTIN_THEMES.indexOf(code);
        return idx >= 0 ? idx : Integer.MAX_VALUE;
    }

    private boolean hasEditableFiles(Path dir) {
        try (Stream<Path> walk = Files.walk(dir, 3)) {
            return walk.anyMatch(p -> Files.isRegularFile(p) && isEditableTemplateFile(p));
        } catch (IOException e) {
            return false;
        }
    }

    private int countEditableFiles(Path dir) {
        try (Stream<Path> walk = Files.walk(dir, 4)) {
            return (int) walk.filter(p -> Files.isRegularFile(p) && isEditableTemplateFile(p)).count();
        } catch (IOException e) {
            return 0;
        }
    }

    private List<TemplateTreeNode> listTree(Path currentDir, Path rootDir) {
        try {
            List<Path> paths = Files.list(currentDir)
                    .sorted(Comparator
                            .comparing((Path path) -> !Files.isDirectory(path))
                            .thenComparing(path -> path.getFileName().toString().toLowerCase(Locale.ROOT)))
                    .toList();
            List<TemplateTreeNode> result = new ArrayList<>();
            for (Path path : paths) {
                boolean directory = Files.isDirectory(path);
                if (!directory && !isEditableTemplateFile(path)) {
                    continue;
                }
                List<TemplateTreeNode> children = directory ? listTree(path, rootDir) : List.of();
                if (directory && children.isEmpty()) {
                    continue;
                }
                result.add(new TemplateTreeNode(
                        path.getFileName().toString(),
                        toRelativePath(rootDir, path),
                        directory,
                        children
                ));
            }
            return result;
        } catch (IOException e) {
            throw new IllegalStateException("读取模板目录失败: " + currentDir, e);
        }
    }

    private String buildPreviewHtml(String html) {
        String assetBaseUrl = normalizeAssetBaseUrl(cmsTemplateProperties.getAssetBaseUrl());
        if (!StringUtils.hasText(html) || !StringUtils.hasText(assetBaseUrl)) {
            return html;
        }

        String normalizedHtml = html.replace(LOCAL_UPLOAD_PREFIX, assetBaseUrl + "/uploads/");
        Document document = Jsoup.parse(normalizedHtml);
        document.outputSettings().prettyPrint(false);
        if (document.head() != null) {
            document.head().select("base").remove();
            document.head().prependElement("base").attr("href", assetBaseUrl + "/");
        }

        rewriteAttr(document, "href", assetBaseUrl);
        rewriteAttr(document, "src", assetBaseUrl);
        rewriteAttr(document, "poster", assetBaseUrl);
        rewriteAttr(document, "data-src", assetBaseUrl);
        return document.outerHtml();
    }

    private void rewriteAttr(Document document, String attrName, String assetBaseUrl) {
        document.select("[" + attrName + "]").forEach(element -> {
            String value = element.attr(attrName);
            if (!StringUtils.hasText(value)) {
                return;
            }
            element.attr(attrName, rewriteUrl(value, assetBaseUrl));
        });
    }

    private String rewriteUrl(String value, String assetBaseUrl) {
        String trimmed = value.trim();
        if (!StringUtils.hasText(trimmed)) {
            return trimmed;
        }
        if (trimmed.startsWith(LOCAL_UPLOAD_PREFIX)) {
            return assetBaseUrl + trimmed.substring("http://localhost:8080".length());
        }
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.startsWith("//")
                || trimmed.startsWith("#") || trimmed.startsWith("javascript:") || trimmed.startsWith("mailto:")
                || trimmed.startsWith("tel:") || trimmed.startsWith("data:")) {
            return trimmed;
        }
        if (trimmed.startsWith("/")) {
            return assetBaseUrl + trimmed;
        }
        return trimmed;
    }

    private int copyDirectory(Path sourceRoot, Path targetRoot) {
        Counter counter = new Counter();
        try {
            Files.walkFileTree(sourceRoot, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                    Path relative = sourceRoot.relativize(dir);
                    Files.createDirectories(targetRoot.resolve(relative));
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    Path relative = sourceRoot.relativize(file);
                    Files.copy(file, targetRoot.resolve(relative), StandardCopyOption.REPLACE_EXISTING);
                    counter.increment();
                    return FileVisitResult.CONTINUE;
                }
            });
            return counter.value();
        } catch (IOException e) {
            throw new IllegalStateException("复制模板目录失败: " + sourceRoot, e);
        }
    }

    private void zipDirectory(Path sourceDir, Path zipFile) {
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(zipFile), StandardCharsets.UTF_8)) {
            Files.walk(sourceDir)
                    .filter(Files::isRegularFile)
                    .forEach(path -> {
                        Path relative = sourceDir.relativize(path);
                        ZipEntry entry = new ZipEntry(relative.toString().replace('\\', '/'));
                        try {
                            zos.putNextEntry(entry);
                            Files.copy(path, zos);
                            zos.closeEntry();
                        } catch (IOException e) {
                            throw new UncheckedIOException(e);
                        }
                    });
        } catch (UncheckedIOException e) {
            throw new IllegalStateException("打包模板文件失败: " + zipFile, e.getCause());
        } catch (IOException e) {
            throw new IllegalStateException("创建模板压缩包失败: " + zipFile, e);
        }
    }

    private void deleteIfExists(Path path) {
        if (path == null || Files.notExists(path)) {
            return;
        }
        try {
            Files.walkFileTree(path, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    Files.deleteIfExists(file);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                    Files.deleteIfExists(dir);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            throw new IllegalStateException("删除目录失败: " + path, e);
        }
    }

    private Path resolveTemplateFile(Path root, String relativePath, boolean mustExist) {
        if (!StringUtils.hasText(relativePath)) {
            throw new IllegalArgumentException("模板路径不能为空");
        }
        String normalized = relativePath.replace('\\', '/').trim();
        if (normalized.startsWith("/") || normalized.contains("../") || normalized.contains("..\\") || "..".equals(normalized)) {
            throw new IllegalArgumentException("非法模板路径: " + relativePath);
        }

        Path resolved = root.resolve(normalized).normalize();
        if (!resolved.startsWith(root) || resolved.equals(root)) {
            throw new IllegalArgumentException("模板路径超出允许范围: " + relativePath);
        }
        if (!isEditableTemplateFile(resolved)) {
            throw new IllegalArgumentException("仅允许访问 html/css/js/svg/json 模板文件: " + relativePath);
        }
        if (mustExist && Files.notExists(resolved)) {
            throw new IllegalArgumentException("模板文件不存在: " + relativePath);
        }
        return resolved;
    }

    private boolean isEditableTemplateFile(Path path) {
        if (path == null || path.getFileName() == null) {
            return false;
        }
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return ALLOWED_EXTENSIONS.stream().anyMatch(name::endsWith);
    }

    private boolean isHtmlFile(Path path) {
        return path != null && path.getFileName() != null
                && path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".html");
    }

    private Path cmsOutputRootDir() {
        return Path.of(cmsRenderProperties.getOutputDir()).toAbsolutePath().normalize();
    }

    private Path publishRootDir() {
        return Path.of(cmsTemplateProperties.getPublishDir()).toAbsolutePath().normalize();
    }

    private Path resolvePackageDir(Path publishRoot) {
        Path parent = publishRoot.getParent();
        if (parent == null) {
            return publishRoot.resolve("site-packages");
        }
        return parent.resolve("site-packages");
    }

    private String toStaticUrlIfPossible(Path outputRoot, Path file) {
        Path normalizedOutputRoot = outputRoot.toAbsolutePath().normalize();
        Path normalizedFile = file.toAbsolutePath().normalize();
        if (!normalizedFile.startsWith(normalizedOutputRoot)) {
            return null;
        }
        String relative = normalizedOutputRoot.relativize(normalizedFile).toString().replace('\\', '/');
        return normalizePrefix(cmsRenderProperties.getUrlPrefix()) + "/" + relative;
    }

    private void ensureDirectory(Path dir, String message) {
        if (dir == null || Files.notExists(dir) || !Files.isDirectory(dir)) {
            throw new IllegalStateException(message + ": " + dir);
        }
    }

    private String toRelativePath(Path root, Path path) {
        Path relative = root.relativize(path);
        String normalized = relative.toString().replace('\\', '/');
        return ".".equals(normalized) ? "" : normalized;
    }

    private String normalizeAssetBaseUrl(String assetBaseUrl) {
        if (!StringUtils.hasText(assetBaseUrl)) {
            return null;
        }
        String normalized = assetBaseUrl.trim();
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }

    private String normalizePrefix(String prefix) {
        String normalized = StringUtils.hasText(prefix) ? prefix.trim() : "/static/cms-pages";
        if (!normalized.startsWith("/")) {
            normalized = "/" + normalized;
        }
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }

    private record ThemeMeta(
            String code,
            String name,
            String description,
            String accentColor,
            String surfaceColor,
            boolean darkDefault,
            List<String> tags,
            String author
    ) {
    }

    private static final class Counter {
        private int value;

        void increment() {
            value++;
        }

        int value() {
            return value;
        }
    }
}
