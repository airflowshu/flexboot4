package com.yunlbd.flexboot4.service.cms.impl;

import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.relation.RelationManager;
import com.mybatisflex.core.update.UpdateChain;
import com.yunlbd.flexboot4.common.exception.BusinessException;
import com.yunlbd.flexboot4.config.CmsRenderProperties;
import com.yunlbd.flexboot4.config.CmsTemplateProperties;
import com.yunlbd.flexboot4.entity.cms.ArticleStatusEnum;
import com.yunlbd.flexboot4.entity.cms.CmsArticle;
import com.yunlbd.flexboot4.entity.cms.CmsArticleFile;
import com.yunlbd.flexboot4.entity.cms.CmsCategory;
import com.yunlbd.flexboot4.entity.cms.CmsSite;
import com.yunlbd.flexboot4.entity.cms.CmsTag;
import com.yunlbd.flexboot4.entity.cms.CmsTemplatePublishRecord;
import com.yunlbd.flexboot4.entity.cms.table.CmsArticleFileTableDef;
import com.yunlbd.flexboot4.entity.cms.table.CmsArticleTableDef;
import com.yunlbd.flexboot4.entity.cms.table.CmsCategoryTableDef;
import com.yunlbd.flexboot4.entity.cms.table.CmsTagTableDef;
import com.yunlbd.flexboot4.entity.sys.SysFile;
import com.yunlbd.flexboot4.mapper.CmsArticleFileMapper;
import com.yunlbd.flexboot4.mapper.CmsArticleMapper;
import com.yunlbd.flexboot4.mapper.CmsCategoryMapper;
import com.yunlbd.flexboot4.mapper.CmsTagMapper;
import com.yunlbd.flexboot4.service.cms.CmsSitePublishService;
import com.yunlbd.flexboot4.service.cms.CmsSiteService;
import com.yunlbd.flexboot4.service.cms.CmsTemplatePublishRecordService;
import com.yunlbd.flexboot4.service.cms.CmsTemplateService;
import com.yunlbd.flexboot4.service.sys.FileManagerService;
import com.yunlbd.flexboot4.service.sys.SysFileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.thymeleaf.IEngineConfiguration;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.templateresolver.FileTemplateResolver;
import org.thymeleaf.templateresolver.ITemplateResolver;
import org.thymeleaf.templateresolver.StringTemplateResolver;
import org.thymeleaf.templateresolver.TemplateResolution;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.File;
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
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Slf4j
@Service
@RequiredArgsConstructor
public class CmsSitePublishServiceImpl implements CmsSitePublishService {

    private static final DateTimeFormatter PUBLISH_NAME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter RFC822_FORMATTER = DateTimeFormatter.RFC_1123_DATE_TIME;
    private static final Pattern PUBLIC_MEDIA_URL_PATTERN = Pattern.compile("/api/public/cms/media/([a-zA-Z0-9_-]+)");
    private static final Pattern THEME_CODE_PATTERN = Pattern.compile("^[a-zA-Z0-9][a-zA-Z0-9_-]{0,49}$");
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final String BASE_PATH_TOKEN = "{{BASE_PATH}}";

    private final CmsTemplateProperties cmsTemplateProperties;
    private final CmsRenderProperties cmsRenderProperties;
    private final CmsSiteService cmsSiteService;
    private final CmsCategoryMapper categoryMapper;
    private final CmsArticleMapper articleMapper;
    private final CmsTagMapper tagMapper;
    private final CmsArticleFileMapper articleFileMapper;
    private final CmsTemplatePublishRecordService publishRecordService;
    private final SysFileService sysFileService;
    private final FileManagerService fileManagerService;

    @Override
    public void ensureDefaultThemeInitialized(boolean forceReset) {
        if (forceReset) {
            ensureThemeInitialized(defaultThemeCode(), true);
            return;
        }
        if (!cmsTemplateProperties.isAutoInitDefaultTheme()) {
            return;
        }
        for (String builtin : BUILTIN_THEMES) {
            extractBuiltinThemeToDir(builtin, resolveThemeDir(builtin), false);
        }
    }

    @Override
    public void ensureThemeInitialized(String themeCode, boolean forceReset) {
        String effective = normalizeThemeCodeOrDefault(themeCode);
        if (!isBuiltinTheme(effective)) {
            if (forceReset) {
                throw new BusinessException(400, "仅内置主题支持恢复默认文件，当前为自定义主题: " + effective);
            }
            return;
        }
        if (!forceReset && !cmsTemplateProperties.isAutoInitDefaultTheme()) {
            return;
        }
        extractBuiltinThemeToDir(effective, resolveThemeDir(effective), forceReset);
    }

    @Override
    public String resolveActiveThemeCode() {
        try {
            CmsSite site = cmsSiteService != null ? cmsSiteService.getOrCreateDefaultSite() : null;
            if (site != null && StringUtils.hasText(site.getActiveTheme())) {
                String candidate = site.getActiveTheme().trim();
                if (THEME_CODE_PATTERN.matcher(candidate).matches()) {
                    return candidate;
                }
            }
        } catch (Exception e) {
            log.warn("读取站点当前启用主题失败，回退默认主题: {}", e.getMessage());
        }
        return defaultThemeCode();
    }

    @Override
    public Path resolveThemesBaseDir() {
        return resolveThemesBaseDir(cmsTemplateProperties);
    }

    @Override
    public Path resolveThemeDir(String themeCode) {
        String effective = normalizeThemeCodeOrDefault(themeCode);
        return resolveThemeDir(cmsTemplateProperties, effective);
    }

    @Override
    public boolean isBuiltinTheme(String themeCode) {
        return StringUtils.hasText(themeCode) && BUILTIN_THEMES.contains(themeCode.trim());
    }

    public static Path resolveThemesBaseDir(CmsTemplateProperties properties) {
        if (properties != null && StringUtils.hasText(properties.getThemesDir())) {
            return Path.of(properties.getThemesDir().trim()).toAbsolutePath().normalize();
        }
        Path defaultRoot = properties != null && StringUtils.hasText(properties.getRootDir())
                ? Path.of(properties.getRootDir()).toAbsolutePath().normalize()
                : Path.of(System.getProperty("user.home"), "flexboot4-cms-pages", "templates", "default").toAbsolutePath().normalize();
        Path parent = defaultRoot.getParent();
        return parent != null ? parent : defaultRoot.resolveSibling("templates");
    }

    public static Path resolveThemeDir(CmsTemplateProperties properties, String themeCode) {
        String defaultCode = properties != null && StringUtils.hasText(properties.getDefaultTheme())
                ? properties.getDefaultTheme().trim()
                : "default";
        String normalized = StringUtils.hasText(themeCode) ? themeCode.trim() : defaultCode;
        if (!THEME_CODE_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("非法主题编码: " + themeCode);
        }
        if (defaultCode.equals(normalized) && properties != null && StringUtils.hasText(properties.getRootDir())) {
            return Path.of(properties.getRootDir()).toAbsolutePath().normalize();
        }
        Path base = resolveThemesBaseDir(properties);
        Path resolved = base.resolve(normalized).normalize();
        if (!resolved.startsWith(base) || resolved.equals(base)) {
            throw new IllegalArgumentException("主题路径越界: " + themeCode);
        }
        return resolved;
    }

    private void extractBuiltinThemeToDir(String themeName, Path rootDir, boolean forceReset) {
        try {
            boolean alreadyHasTemplates = Files.exists(rootDir) && hasAnyTemplateFile(rootDir);
            Files.createDirectories(rootDir);
            String pattern = "classpath*:cms-themes/" + themeName + "/**";
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] resources = resolver.getResources(pattern);
            String marker = "cms-themes/" + themeName + "/";

            int copied = 0;
            for (Resource resource : resources) {
                if (!resource.exists() || !resource.isReadable()) {
                    continue;
                }
                String urlStr = resource.getURL().toString();
                int idx = urlStr.indexOf(marker);
                if (idx < 0) {
                    continue;
                }
                String relativePath = urlStr.substring(idx + marker.length());
                if (!StringUtils.hasText(relativePath) || relativePath.endsWith("/")) {
                    continue;
                }
                if (alreadyHasTemplates && !forceReset && !"theme.json".equals(relativePath)) {
                    continue;
                }
                Path target = rootDir.resolve(relativePath).normalize();
                if (!target.startsWith(rootDir)) {
                    continue;
                }
                if (!forceReset && Files.exists(target)) {
                    continue;
                }
                Files.createDirectories(target.getParent());
                try (InputStream in = resource.getInputStream()) {
                    Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                }
                copied++;
            }
            if (copied > 0) {
                log.info("CMS 主题 [{}] 已初始化 {} 个文件至: {} (forceReset={})", themeName, copied, rootDir, forceReset);
            }
        } catch (IOException e) {
            throw new IllegalStateException("初始化 CMS 主题失败 (" + themeName + "): " + rootDir, e);
        }
    }

    @Override
    public CmsTemplateService.PublishResult publishSite() {
        return publishSite(resolveActiveThemeCode());
    }

    @Override
    public CmsTemplateService.PublishResult publishSite(String themeCode) {
        long startNs = System.nanoTime();
        String effectiveTheme = normalizeThemeCodeOrDefault(themeCode);
        if (cmsTemplateProperties.isAutoInitDefaultTheme()) {
            ensureDefaultThemeInitialized(false);
        }
        ensureThemeInitialized(effectiveTheme, false);

        Path rootDir = resolveThemeDir(effectiveTheme);
        if (Files.notExists(rootDir) || !Files.isDirectory(rootDir)) {
            throw new BusinessException(404, "主题目录不存在: " + effectiveTheme);
        }
        Path outputRoot = cmsOutputRootDir();
        Path publishRoot = publishRootDir();
        Path publishCurrentDir = publishRoot.resolve("current");
        String publishName = "site-publish-" + LocalDateTime.now().format(PUBLISH_NAME_FORMATTER);
        Path stagingDir = publishRoot.resolve(".staging-" + publishName);
        Path packageDir = resolvePackageDir(publishRoot);
        Path zipFile = packageDir.resolve(publishName + ".zip");

        CmsTemplatePublishRecord record = CmsTemplatePublishRecord.builder()
                .publishName(publishName)
                .publishMode("SITE_BUILD")
                .themeCode(effectiveTheme)
                .templateRootDir(rootDir.toString())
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
            deleteIfExists(stagingDir);
            Files.createDirectories(stagingDir);

            // 1. 拷贝静态资产（CSS / JS / SVG）到 staging/assets
            copyThemeAssets(effectiveTheme, rootDir, stagingDir.resolve("assets"));

            // 2. 加载数据库真实内容并导出媒体/附件至 staging/assets
            SiteDataSnapshot snapshot = loadSiteDataSnapshot(true, stagingDir);

            // 3. 构建 Thymeleaf 引擎（工作区优先 + classpath 兜底）
            TemplateEngine engine = createTemplateEngine(effectiveTheme, rootDir, null, null);

            // 4. 渲染首页
            renderIndexPage(engine, snapshot, stagingDir.resolve("index.html"));

            // 5. 渲染所有启用栏目（列表分页页 / 单页栏目）
            for (CategoryView cat : snapshot.allCategories) {
                renderCategoryPages(engine, snapshot, cat, stagingDir);
            }

            // 6. 渲染每篇已发布文章详情页
            for (int i = 0; i < snapshot.articles.size(); i++) {
                ArticleView article = snapshot.articles.get(i);
                ArticleView prev = i > 0 ? snapshot.articles.get(i - 1) : null;
                ArticleView next = i + 1 < snapshot.articles.size() ? snapshot.articles.get(i + 1) : null;
                renderArticleDetailPage(engine, snapshot, article, prev, next, stagingDir);
            }

            // 7. 渲染标签总览与单标签页
            renderTagsPages(engine, snapshot, stagingDir);

            // 8. 渲染纯静态搜索页与搜索索引 JSON
            renderSearchPageAndIndex(engine, snapshot, stagingDir);

            // 9. 渲染 404.html / sitemap.xml / rss.xml
            render404Page(engine, snapshot, stagingDir.resolve("404.html"));
            writeSitemapXml(snapshot, stagingDir.resolve("sitemap.xml"));
            writeRssXml(snapshot, stagingDir.resolve("rss.xml"));

            // 10. 原子替换 current 目录 & 打 ZIP 包
            deleteIfExists(publishCurrentDir);
            moveDirectory(stagingDir, publishCurrentDir);
            zipDirectory(publishCurrentDir, zipFile);

            int totalFiles = countFiles(publishCurrentDir);
            long durationMs = (System.nanoTime() - startNs) / 1_000_000L;

            // 11. 回写已发布文章的 static_url
            String baseUrlPrefix = normalizePrefix(cmsRenderProperties.getUrlPrefix());
            for (ArticleView art : snapshot.articles) {
                String computedUrl = toStaticUrlIfPossible(outputRoot, publishCurrentDir.resolve(art.relativePath()));
                String staticUrl = StringUtils.hasText(computedUrl)
                        ? computedUrl
                        : baseUrlPrefix + "/site-published/current/" + art.relativePath();
                UpdateChain.of(new CmsArticle(), articleMapper)
                        .set(CmsArticleTableDef.CMS_ARTICLE.STATIC_URL, staticUrl)
                        .where(CmsArticleTableDef.CMS_ARTICLE.ID.eq(art.id()))
                        .update();
            }

            String indexRelativeUrl = toStaticUrlIfPossible(outputRoot, publishCurrentDir.resolve("index.html"));
            String zipRelativeUrl = toStaticUrlIfPossible(outputRoot, zipFile);

            record.setStatus("SUCCESS");
            record.setFileCount(totalFiles);
            record.setArticleCount(snapshot.articles.size());
            record.setCategoryCount(snapshot.allCategories.size());
            record.setDurationMs(durationMs);
            record.setIndexRelativeUrl(indexRelativeUrl);
            record.setZipRelativeUrl(zipRelativeUrl);
            publishRecordService.save(record);

            return new CmsTemplateService.PublishResult(
                    record.getId(),
                    publishName,
                    record.getStatus(),
                    publishCurrentDir.toString(),
                    indexRelativeUrl,
                    indexRelativeUrl,
                    zipRelativeUrl,
                    zipRelativeUrl,
                    totalFiles,
                    null,
                    "SITE_BUILD",
                    snapshot.articles.size(),
                    snapshot.allCategories.size(),
                    durationMs,
                    effectiveTheme
            );
        } catch (Exception e) {
            deleteIfExists(stagingDir);
            record.setDurationMs((System.nanoTime() - startNs) / 1_000_000L);
            record.setErrorMessage(e.getMessage());
            publishRecordService.save(record);
            throw new IllegalStateException("静态站点发布失败: " + e.getMessage(), e);
        }
    }

    @Override
    public String renderArticlePreview(CmsArticle article) {
        if (article == null || !StringUtils.hasText(article.getId())) {
            throw new BusinessException(400, "文章不存在");
        }
        String effectiveTheme = resolveActiveThemeCode();
        ensureThemeInitialized(effectiveTheme, false);
        Path rootDir = resolveThemeDir(effectiveTheme);
        Path previewDir = cmsOutputRootDir().resolve("preview").resolve(effectiveTheme);
        try {
            Files.createDirectories(previewDir);
            copyThemeAssets(effectiveTheme, rootDir, previewDir.resolve("assets"));

            SiteDataSnapshot snapshot = loadSiteDataSnapshot(false, null);
            ArticleView target = snapshot.articleById.get(article.getId());
            if (target == null) {
                RelationManager.queryRelations(articleMapper, List.of(article));
                target = buildArticleView(article, snapshot.categoryById, snapshot.tagById, false, null, new HashSet<>());
            }

            TemplateEngine engine = createTemplateEngine(effectiveTheme, rootDir, null, null);
            String basePath = "./";
            Context ctx = baseContext(snapshot, basePath,
                    target.title() + " - " + snapshot.site.siteName(),
                    firstNonBlank(target.seoDescription(), target.summary(), snapshot.site.seoDescription()),
                    firstNonBlank(target.seoKeywords(), snapshot.site.seoKeywords()),
                    target.category() != null ? target.category().rootCode() : "");

            ctx.setVariable("article", target);
            ctx.setVariable("prevArticle", null);
            ctx.setVariable("nextArticle", null);
            ctx.setVariable("relatedArticles", findRelatedArticles(snapshot, target));

            String html = engine.process("article", ctx);
            Path outFile = previewDir.resolve(article.getId() + ".html");
            Files.writeString(outFile, html, StandardCharsets.UTF_8);

            return normalizePrefix(cmsRenderProperties.getUrlPrefix()) + "/preview/" + effectiveTheme + "/" + article.getId() + ".html";
        } catch (IOException e) {
            throw new IllegalStateException("生成文章预览页失败", e);
        }
    }

    @Override
    public String renderTemplatePreview(String relativePath, String rawContent, String previewType, String targetId) {
        return renderTemplatePreview(resolveActiveThemeCode(), relativePath, rawContent, previewType, targetId);
    }

    @Override
    public String renderTemplatePreview(String themeCode, String relativePath, String rawContent, String previewType, String targetId) {
        String effectiveTheme = normalizeThemeCodeOrDefault(themeCode);
        ensureThemeInitialized(effectiveTheme, false);
        Path rootDir = resolveThemeDir(effectiveTheme);
        Path previewDir = cmsOutputRootDir().resolve("preview").resolve(effectiveTheme);
        try {
            Files.createDirectories(previewDir);
            copyThemeAssets(effectiveTheme, rootDir, previewDir.resolve("assets"));
        } catch (IOException e) {
            log.warn("复制预览静态资产失败: {}", e.getMessage());
        }

        String normalizedPath = relativePath == null ? "" : relativePath.replace('\\', '/').trim();
        String lower = normalizedPath.toLowerCase(Locale.ROOT);

        if (lower.endsWith(".svg")) {
            return wrapSvgPreview(rawContent);
        }
        if (lower.endsWith(".json")) {
            return wrapJsonPreview(rawContent);
        }

        SiteDataSnapshot snapshot = loadSiteDataSnapshot(false, null);
        String basePath = normalizePrefix(cmsRenderProperties.getUrlPrefix()) + "/preview/" + effectiveTheme + "/";

        String overrideTemplateName = null;
        String overrideContent = null;
        if (lower.endsWith(".html")) {
            overrideTemplateName = stripHtmlSuffix(normalizedPath);
            overrideContent = rawContent;
        }

        String effectiveType = resolvePreviewType(previewType, normalizedPath);
        TemplateEngine engine = createTemplateEngine(effectiveTheme, rootDir, overrideTemplateName, overrideContent);

        String renderedHtml = switch (effectiveType) {
            case "CATEGORY" -> renderCategoryPreviewHtml(engine, snapshot, basePath, targetId);
            case "PAGE" -> renderSinglePagePreviewHtml(engine, snapshot, basePath, targetId);
            case "ARTICLE" -> renderArticlePreviewHtml(engine, snapshot, basePath, targetId);
            case "TAGS" -> renderTagsPreviewHtml(engine, snapshot, basePath);
            case "TAG" -> renderSingleTagPreviewHtml(engine, snapshot, basePath, targetId);
            case "SEARCH" -> renderSearchPreviewHtml(engine, snapshot, basePath);
            case "404" -> render404PreviewHtml(engine, snapshot, basePath);
            default -> renderIndexPreviewHtml(engine, snapshot, basePath);
        };

        if (lower.endsWith(".css")) {
            return injectInlineStyle(renderedHtml, rawContent);
        }
        if (lower.endsWith(".js")) {
            return injectInlineScript(renderedHtml, rawContent);
        }
        return renderedHtml;
    }

    // ==================== 页面渲染 ====================

    private void renderIndexPage(TemplateEngine engine, SiteDataSnapshot snapshot, Path outputFile) throws IOException {
        Context ctx = buildIndexContext(snapshot, "./");
        writeHtml(outputFile, engine.process("index", ctx));
    }

    private String renderIndexPreviewHtml(TemplateEngine engine, SiteDataSnapshot snapshot, String basePath) {
        return engine.process("index", buildIndexContext(snapshot, basePath));
    }

    private Context buildIndexContext(SiteDataSnapshot snapshot, String basePath) {
        Context ctx = baseContext(snapshot, basePath,
                snapshot.site.siteName() + (StringUtils.hasText(snapshot.site.siteSubtitle()) ? " - " + snapshot.site.siteSubtitle() : ""),
                snapshot.site.seoDescription(),
                snapshot.site.seoKeywords(),
                "home");

        List<ArticleView> featured = snapshot.articles.stream()
                .filter(a -> a.top() || a.recommend())
                .limit(3)
                .toList();
        if (featured.isEmpty()) {
            featured = snapshot.articles.stream().limit(3).toList();
        }
        List<ArticleView> latest = snapshot.articles.stream().limit(9).toList();

        List<CategorySectionView> sections = new ArrayList<>();
        for (CategoryView rootCat : snapshot.navCategories) {
            if ("page.html".equalsIgnoreCase(rootCat.templateName())) {
                continue;
            }
            List<ArticleView> catArticles = snapshot.articlesByCategoryBranch
                    .getOrDefault(rootCat.id(), List.of())
                    .stream()
                    .limit(5)
                    .toList();
            if (!catArticles.isEmpty()) {
                sections.add(new CategorySectionView(rootCat, catArticles));
            }
        }

        ctx.setVariable("featuredArticles", featured);
        ctx.setVariable("latestArticles", latest);
        ctx.setVariable("categorySections", sections);
        return ctx;
    }

    private void renderCategoryPages(TemplateEngine engine, SiteDataSnapshot snapshot, CategoryView cat, Path stagingDir) throws IOException {
        if ("page.html".equalsIgnoreCase(cat.templateName())) {
            List<ArticleView> list = snapshot.articlesByCategoryBranch.getOrDefault(cat.id(), List.of());
            ArticleView pageArticle = list.isEmpty() ? null : list.getFirst();
            String basePath = "../../";
            Context ctx = baseContext(snapshot, basePath,
                    cat.categoryName() + " - " + snapshot.site.siteName(),
                    firstNonBlank(pageArticle != null ? pageArticle.summary() : null, cat.description(), snapshot.site.seoDescription()),
                    firstNonBlank(pageArticle != null ? pageArticle.seoKeywords() : null, snapshot.site.seoKeywords()),
                    cat.rootCode());
            ctx.setVariable("currentCategory", cat);
            ctx.setVariable("article", pageArticle);
            writeHtml(stagingDir.resolve("category").resolve(cat.categoryCode()).resolve("index.html"),
                    engine.process("page", ctx));
            return;
        }

        List<ArticleView> allInCat = snapshot.articlesByCategoryBranch.getOrDefault(cat.id(), List.of());
        int pageSize = Math.max(1, snapshot.site.pageSize());
        int totalPages = Math.max(1, (int) Math.ceil((double) allInCat.size() / pageSize));

        CategoryView rootCat = cat.parent() != null ? snapshot.categoryById.getOrDefault(cat.parent().id(), cat) : cat;
        List<CategoryView> subCats = rootCat.children();

        for (int p = 1; p <= totalPages; p++) {
            int from = (p - 1) * pageSize;
            int to = Math.min(from + pageSize, allInCat.size());
            List<ArticleView> pageItems = from < to ? allInCat.subList(from, to) : List.of();
            String basePath = p == 1 ? "../../" : "../../../../";

            PaginationView pagination = buildPagination(cat.categoryCode(), p, totalPages, allInCat.size());
            Context ctx = baseContext(snapshot, basePath,
                    cat.categoryName() + (p > 1 ? " - 第" + p + "页" : "") + " - " + snapshot.site.siteName(),
                    firstNonBlank(cat.description(), snapshot.site.seoDescription()),
                    snapshot.site.seoKeywords(),
                    cat.rootCode());
            ctx.setVariable("currentCategory", cat);
            ctx.setVariable("rootCategory", rootCat);
            ctx.setVariable("subCategories", subCats);
            ctx.setVariable("articles", pageItems);
            ctx.setVariable("pagination", pagination);

            Path outFile = p == 1
                    ? stagingDir.resolve("category").resolve(cat.categoryCode()).resolve("index.html")
                    : stagingDir.resolve("category").resolve(cat.categoryCode()).resolve("page").resolve(String.valueOf(p)).resolve("index.html");
            writeHtml(outFile, engine.process("category", ctx));
        }
    }

    private String renderCategoryPreviewHtml(TemplateEngine engine, SiteDataSnapshot snapshot, String basePath, String targetId) {
        CategoryView cat = StringUtils.hasText(targetId)
                ? snapshot.categoryById.get(targetId)
                : snapshot.allCategories.stream()
                .filter(c -> !"page.html".equalsIgnoreCase(c.templateName()))
                .findFirst()
                .orElse(null);
        if (cat == null) {
            return renderIndexPreviewHtml(engine, snapshot, basePath);
        }
        List<ArticleView> allInCat = snapshot.articlesByCategoryBranch.getOrDefault(cat.id(), List.of());
        int pageSize = Math.max(1, snapshot.site.pageSize());
        List<ArticleView> pageItems = allInCat.stream().limit(pageSize).toList();
        CategoryView rootCat = cat.parent() != null ? snapshot.categoryById.getOrDefault(cat.parent().id(), cat) : cat;

        Context ctx = baseContext(snapshot, basePath,
                cat.categoryName() + " - " + snapshot.site.siteName(),
                firstNonBlank(cat.description(), snapshot.site.seoDescription()),
                snapshot.site.seoKeywords(),
                cat.rootCode());
        ctx.setVariable("currentCategory", cat);
        ctx.setVariable("rootCategory", rootCat);
        ctx.setVariable("subCategories", rootCat.children());
        ctx.setVariable("articles", pageItems);
        ctx.setVariable("pagination", buildPagination(cat.categoryCode(), 1, Math.max(1, (int) Math.ceil((double) allInCat.size() / pageSize)), allInCat.size()));
        return engine.process("category", ctx);
    }

    private String renderSinglePagePreviewHtml(TemplateEngine engine, SiteDataSnapshot snapshot, String basePath, String targetId) {
        CategoryView cat = StringUtils.hasText(targetId)
                ? snapshot.categoryById.get(targetId)
                : snapshot.allCategories.stream()
                .filter(c -> "page.html".equalsIgnoreCase(c.templateName()))
                .findFirst()
                .orElse(snapshot.allCategories.isEmpty() ? null : snapshot.allCategories.getFirst());
        if (cat == null) {
            return renderIndexPreviewHtml(engine, snapshot, basePath);
        }
        List<ArticleView> list = snapshot.articlesByCategoryBranch.getOrDefault(cat.id(), List.of());
        ArticleView pageArticle = list.isEmpty() ? null : list.getFirst();
        Context ctx = baseContext(snapshot, basePath,
                cat.categoryName() + " - " + snapshot.site.siteName(),
                firstNonBlank(cat.description(), snapshot.site.seoDescription()),
                snapshot.site.seoKeywords(),
                cat.rootCode());
        ctx.setVariable("currentCategory", cat);
        ctx.setVariable("article", pageArticle);
        return engine.process("page", ctx);
    }

    private void renderArticleDetailPage(TemplateEngine engine,
                                         SiteDataSnapshot snapshot,
                                         ArticleView article,
                                         ArticleView prev,
                                         ArticleView next,
                                         Path stagingDir) throws IOException {
        String basePath = "../";
        Context ctx = baseContext(snapshot, basePath,
                article.title() + " - " + snapshot.site.siteName(),
                firstNonBlank(article.seoDescription(), article.summary(), snapshot.site.seoDescription()),
                firstNonBlank(article.seoKeywords(), snapshot.site.seoKeywords()),
                article.category() != null ? article.category().rootCode() : "");
        ctx.setVariable("article", article);
        ctx.setVariable("prevArticle", prev);
        ctx.setVariable("nextArticle", next);
        ctx.setVariable("relatedArticles", findRelatedArticles(snapshot, article));

        writeHtml(stagingDir.resolve(article.relativePath()), engine.process("article", ctx));
    }

    private String renderArticlePreviewHtml(TemplateEngine engine, SiteDataSnapshot snapshot, String basePath, String targetId) {
        ArticleView article = StringUtils.hasText(targetId)
                ? snapshot.articleById.get(targetId)
                : (snapshot.articles.isEmpty() ? null : snapshot.articles.getFirst());
        if (article == null) {
            return renderIndexPreviewHtml(engine, snapshot, basePath);
        }
        Context ctx = baseContext(snapshot, basePath,
                article.title() + " - " + snapshot.site.siteName(),
                firstNonBlank(article.seoDescription(), article.summary(), snapshot.site.seoDescription()),
                firstNonBlank(article.seoKeywords(), snapshot.site.seoKeywords()),
                article.category() != null ? article.category().rootCode() : "");
        ctx.setVariable("article", article);
        ctx.setVariable("prevArticle", null);
        ctx.setVariable("nextArticle", null);
        ctx.setVariable("relatedArticles", findRelatedArticles(snapshot, article));
        return engine.process("article", ctx);
    }

    private void renderTagsPages(TemplateEngine engine, SiteDataSnapshot snapshot, Path stagingDir) throws IOException {
        Context tagsCtx = baseContext(snapshot, "../",
                "全部标签 - " + snapshot.site.siteName(),
                snapshot.site.seoDescription(),
                snapshot.site.seoKeywords(),
                "tags");
        tagsCtx.setVariable("tags", snapshot.allTags);
        writeHtml(stagingDir.resolve("tags").resolve("index.html"), engine.process("tags", tagsCtx));

        for (TagView tag : snapshot.allTags) {
            Context tagCtx = baseContext(snapshot, "../",
                    "标签：" + tag.tagName() + " - " + snapshot.site.siteName(),
                    snapshot.site.seoDescription(),
                    tag.tagName() + "," + firstNonBlank(snapshot.site.seoKeywords(), ""),
                    "tags");
            tagCtx.setVariable("currentTag", tag);
            tagCtx.setVariable("articles", snapshot.articlesByTagId.getOrDefault(tag.id(), List.of()));
            writeHtml(stagingDir.resolve(tag.relativePath()), engine.process("tag", tagCtx));
        }
    }

    private String renderTagsPreviewHtml(TemplateEngine engine, SiteDataSnapshot snapshot, String basePath) {
        Context tagsCtx = baseContext(snapshot, basePath,
                "全部标签 - " + snapshot.site.siteName(),
                snapshot.site.seoDescription(),
                snapshot.site.seoKeywords(),
                "tags");
        tagsCtx.setVariable("tags", snapshot.allTags);
        return engine.process("tags", tagsCtx);
    }

    private String renderSingleTagPreviewHtml(TemplateEngine engine, SiteDataSnapshot snapshot, String basePath, String targetId) {
        TagView tag = StringUtils.hasText(targetId)
                ? snapshot.tagById.get(targetId)
                : (snapshot.allTags.isEmpty() ? null : snapshot.allTags.getFirst());
        if (tag == null) {
            return renderTagsPreviewHtml(engine, snapshot, basePath);
        }
        Context tagCtx = baseContext(snapshot, basePath,
                "标签：" + tag.tagName() + " - " + snapshot.site.siteName(),
                snapshot.site.seoDescription(),
                tag.tagName(),
                "tags");
        tagCtx.setVariable("currentTag", tag);
        tagCtx.setVariable("articles", snapshot.articlesByTagId.getOrDefault(tag.id(), List.of()));
        return engine.process("tag", tagCtx);
    }

    private void renderSearchPageAndIndex(TemplateEngine engine, SiteDataSnapshot snapshot, Path stagingDir) throws IOException {
        String searchJson = buildSearchIndexJson(snapshot);
        Files.writeString(stagingDir.resolve("search-index.json"), searchJson, StandardCharsets.UTF_8);

        Context ctx = baseContext(snapshot, "../",
                "站内搜索 - " + snapshot.site.siteName(),
                snapshot.site.seoDescription(),
                snapshot.site.seoKeywords(),
                "search");
        ctx.setVariable("searchIndexJson", searchJson);
        writeHtml(stagingDir.resolve("search").resolve("index.html"), engine.process("search", ctx));
    }

    private String renderSearchPreviewHtml(TemplateEngine engine, SiteDataSnapshot snapshot, String basePath) {
        Context ctx = baseContext(snapshot, basePath,
                "站内搜索 - " + snapshot.site.siteName(),
                snapshot.site.seoDescription(),
                snapshot.site.seoKeywords(),
                "search");
        ctx.setVariable("searchIndexJson", buildSearchIndexJson(snapshot));
        return engine.process("search", ctx);
    }

    private void render404Page(TemplateEngine engine, SiteDataSnapshot snapshot, Path outputFile) throws IOException {
        Context ctx = baseContext(snapshot, "./",
                "页面不存在 - " + snapshot.site.siteName(),
                snapshot.site.seoDescription(),
                snapshot.site.seoKeywords(),
                "");
        writeHtml(outputFile, engine.process("404", ctx));
    }

    private String render404PreviewHtml(TemplateEngine engine, SiteDataSnapshot snapshot, String basePath) {
        Context ctx = baseContext(snapshot, basePath,
                "页面不存在 - " + snapshot.site.siteName(),
                snapshot.site.seoDescription(),
                snapshot.site.seoKeywords(),
                "");
        return engine.process("404", ctx);
    }

    private void writeSitemapXml(SiteDataSnapshot snapshot, Path outputFile) throws IOException {
        String base = normalizeSiteExternalBase(snapshot.site.siteUrl());
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        appendSitemapUrl(sb, base + "index.html", snapshot.summary.publishedAtDate(), "1.0");
        for (CategoryView cat : snapshot.allCategories) {
            appendSitemapUrl(sb, base + cat.relativePath(), snapshot.summary.publishedAtDate(), "0.8");
        }
        for (ArticleView art : snapshot.articles) {
            appendSitemapUrl(sb, base + art.relativePath(), art.publishTimeText(), "0.9");
        }
        for (TagView tag : snapshot.allTags) {
            appendSitemapUrl(sb, base + tag.relativePath(), snapshot.summary.publishedAtDate(), "0.6");
        }
        sb.append("</urlset>\n");
        writeHtml(outputFile, sb.toString());
    }

    private void writeRssXml(SiteDataSnapshot snapshot, Path outputFile) throws IOException {
        String base = normalizeSiteExternalBase(snapshot.site.siteUrl());
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<rss version=\"2.0\">\n<channel>\n");
        sb.append("  <title>").append(escapeXml(snapshot.site.siteName())).append("</title>\n");
        sb.append("  <link>").append(escapeXml(base + "index.html")).append("</link>\n");
        sb.append("  <description>").append(escapeXml(snapshot.site.seoDescription())).append("</description>\n");
        snapshot.articles.stream().limit(20).forEach(art -> {
            sb.append("  <item>\n");
            sb.append("    <title>").append(escapeXml(art.title())).append("</title>\n");
            sb.append("    <link>").append(escapeXml(base + art.relativePath())).append("</link>\n");
            sb.append("    <guid>").append(escapeXml(art.id())).append("</guid>\n");
            sb.append("    <pubDate>").append(escapeXml(art.rfc822Date())).append("</pubDate>\n");
            sb.append("    <description>").append(escapeXml(firstNonBlank(art.summary(), art.title()))).append("</description>\n");
            sb.append("  </item>\n");
        });
        sb.append("</channel>\n</rss>\n");
        writeHtml(outputFile, sb.toString());
    }

    // ==================== 数据快照构建与媒体自包含导出 ====================

    private SiteDataSnapshot loadSiteDataSnapshot(boolean exportMedia, Path stagingDir) {
        CmsSite siteEntity = cmsSiteService.getOrCreateDefaultSite();

        List<CmsCategory> rawCategories = categoryMapper.selectListByQuery(
                QueryWrapper.create()
                        .where(CmsCategoryTableDef.CMS_CATEGORY.STATUS.eq(1))
                        .and(CmsCategoryTableDef.CMS_CATEGORY.DEL_FLAG.eq(0))
                        .orderBy(CmsCategoryTableDef.CMS_CATEGORY.SORT_ORDER, true)
                        .orderBy(CmsCategoryTableDef.CMS_CATEGORY.CREATE_TIME, true)
        );

        List<CmsArticle> rawArticles = articleMapper.selectListByQuery(
                QueryWrapper.create()
                        .where(CmsArticleTableDef.CMS_ARTICLE.STATUS.eq(ArticleStatusEnum.PUBLISHED.name()))
                        .and(CmsArticleTableDef.CMS_ARTICLE.DEL_FLAG.eq(0))
                        .orderBy(CmsArticleTableDef.CMS_ARTICLE.IS_TOP, false)
                        .orderBy(CmsArticleTableDef.CMS_ARTICLE.SORT_ORDER, true)
                        .orderBy(CmsArticleTableDef.CMS_ARTICLE.PUBLISH_TIME, false)
                        .orderBy(CmsArticleTableDef.CMS_ARTICLE.CREATE_TIME, false)
        );
        if (rawArticles != null && !rawArticles.isEmpty()) {
            RelationManager.queryRelations(articleMapper, rawArticles);
        }

        List<CmsTag> rawTags = tagMapper.selectListByQuery(
                QueryWrapper.create()
                        .where(CmsTagTableDef.CMS_TAG.DEL_FLAG.eq(0))
                        .orderBy(CmsTagTableDef.CMS_TAG.USE_COUNT, false)
                        .orderBy(CmsTagTableDef.CMS_TAG.TAG_NAME, true)
        );

        Map<String, List<CmsArticleFile>> filesByArticleId = loadArticleFilesMap(rawArticles);
        Map<String, String> exportedMediaCache = new HashMap<>();

        // 构建站点视图
        String logoUrl = resolveMediaUrl(siteEntity.getLogoFileId(), "assets/logo.svg", exportMedia, stagingDir, exportedMediaCache);
        String faviconUrl = resolveMediaUrl(siteEntity.getFaviconFileId(), "assets/favicon.svg", exportMedia, stagingDir, exportedMediaCache);
        List<FooterGroupView> footerGroups = parseFooterGroups(siteEntity.getFooterLinksJson());
        SiteView siteView = new SiteView(
                siteEntity.getSiteName(),
                siteEntity.getSiteSubtitle(),
                siteEntity.getSiteUrl(),
                logoUrl,
                faviconUrl,
                siteEntity.getSeoKeywords(),
                siteEntity.getSeoDescription(),
                siteEntity.getCopyright(),
                siteEntity.getIcpNumber(),
                firstNonBlank(siteEntity.getThemeColor(), "#2563eb"),
                siteEntity.getPageSize() != null && siteEntity.getPageSize() > 0 ? siteEntity.getPageSize() : 6,
                siteEntity.getHeroTitle(),
                siteEntity.getHeroSubtitle(),
                siteEntity.getHeroCtaText(),
                siteEntity.getHeroCtaUrl(),
                footerGroups
        );

        // 先构造标签与栏目初步结构
        Map<String, CmsCategory> rawCategoryMap = new LinkedHashMap<>();
        if (rawCategories != null) {
            for (CmsCategory c : rawCategories) {
                rawCategoryMap.put(c.getId(), c);
            }
        }

        // 统计各栏目直属及分支文章数
        Map<String, List<CmsArticle>> directArticlesByCat = new HashMap<>();
        if (rawArticles != null) {
            for (CmsArticle a : rawArticles) {
                if (StringUtils.hasText(a.getCategoryId())) {
                    directArticlesByCat.computeIfAbsent(a.getCategoryId(), k -> new ArrayList<>()).add(a);
                }
            }
        }

        // 组装栏目树
        Map<String, List<CmsCategory>> rawChildrenMap = new LinkedHashMap<>();
        if (rawCategories != null) {
            for (CmsCategory c : rawCategories) {
                if (StringUtils.hasText(c.getParentId()) && rawCategoryMap.containsKey(c.getParentId())) {
                    rawChildrenMap.computeIfAbsent(c.getParentId(), k -> new ArrayList<>()).add(c);
                }
            }
        }

        Map<String, CategoryView> categoryById = new LinkedHashMap<>();
        List<CategoryView> allCategories = new ArrayList<>();
        List<CategoryView> navCategories = new ArrayList<>();

        if (rawCategories != null) {
            // 第一轮构建父级（parent == null 或父级不在启用列表）
            for (CmsCategory c : rawCategories) {
                if (!StringUtils.hasText(c.getParentId()) || !rawCategoryMap.containsKey(c.getParentId())) {
                    List<CmsCategory> rawChildren = rawChildrenMap.getOrDefault(c.getId(), List.of());
                    int branchCount = directArticlesByCat.getOrDefault(c.getId(), List.of()).size();
                    for (CmsCategory child : rawChildren) {
                        branchCount += directArticlesByCat.getOrDefault(child.getId(), List.of()).size();
                    }
                    List<CategoryView> childViews = new ArrayList<>();
                    CategoryView rootView = new CategoryView(
                            c.getId(),
                            null,
                            c.getCategoryName(),
                            c.getCategoryCode(),
                            c.getDescription(),
                            resolveMediaUrl(c.getCoverFileId(), "assets/default-cover.svg", exportMedia, stagingDir, exportedMediaCache),
                            firstNonBlank(c.getTemplateName(), "category.html"),
                            "category/" + c.getCategoryCode() + "/index.html",
                            c.getCategoryCode(),
                            branchCount,
                            null,
                            childViews
                    );
                    categoryById.put(c.getId(), rootView);
                    allCategories.add(rootView);
                    if (!Boolean.FALSE.equals(c.getShowInNav())) {
                        navCategories.add(rootView);
                    }

                    for (CmsCategory child : rawChildren) {
                        int childCount = directArticlesByCat.getOrDefault(child.getId(), List.of()).size();
                        CategoryView childView = new CategoryView(
                                child.getId(),
                                rootView.id(),
                                child.getCategoryName(),
                                child.getCategoryCode(),
                                child.getDescription(),
                                resolveMediaUrl(child.getCoverFileId(), "assets/default-cover.svg", exportMedia, stagingDir, exportedMediaCache),
                                firstNonBlank(child.getTemplateName(), "category.html"),
                                "category/" + child.getCategoryCode() + "/index.html",
                                rootView.categoryCode(),
                                childCount,
                                rootView,
                                List.of()
                        );
                        childViews.add(childView);
                        categoryById.put(child.getId(), childView);
                        allCategories.add(childView);
                    }
                }
            }
        }

        // 计算标签在已发布文章中的使用次数
        Map<String, Integer> publishedCountByTag = new HashMap<>();
        if (rawArticles != null) {
            for (CmsArticle a : rawArticles) {
                if (a.getTags() != null) {
                    for (CmsTag t : a.getTags()) {
                        publishedCountByTag.merge(t.getId(), 1, Integer::sum);
                    }
                }
            }
        }

        Map<String, TagView> tagById = new LinkedHashMap<>();
        List<TagView> allTags = new ArrayList<>();
        if (rawTags != null) {
            for (CmsTag t : rawTags) {
                TagView tv = new TagView(
                        t.getId(),
                        t.getTagName(),
                        firstNonBlank(t.getTagColor(), "#2563eb"),
                        t.getUseCount() != null ? t.getUseCount() : 0,
                        publishedCountByTag.getOrDefault(t.getId(), 0),
                        "tag/" + t.getId() + ".html"
                );
                tagById.put(t.getId(), tv);
                allTags.add(tv);
            }
        }

        // 构建文章视图
        List<ArticleView> articles = new ArrayList<>();
        Map<String, ArticleView> articleById = new LinkedHashMap<>();
        Map<String, List<ArticleView>> articlesByCategoryBranch = new HashMap<>();
        Map<String, List<ArticleView>> articlesByTagId = new HashMap<>();
        Set<String> usedSegments = new HashSet<>();

        if (rawArticles != null) {
            for (CmsArticle a : rawArticles) {
                List<CmsArticleFile> attached = filesByArticleId.getOrDefault(a.getId(), List.of());
                ArticleView view = buildArticleView(a, categoryById, tagById, exportMedia, stagingDir, usedSegments, attached, exportedMediaCache);
                articles.add(view);
                articleById.put(view.id(), view);

                if (view.category() != null) {
                    articlesByCategoryBranch.computeIfAbsent(view.category().id(), k -> new ArrayList<>()).add(view);
                    if (view.category().parent() != null) {
                        articlesByCategoryBranch.computeIfAbsent(view.category().parent().id(), k -> new ArrayList<>()).add(view);
                    }
                }
                for (TagView tag : view.tags()) {
                    articlesByTagId.computeIfAbsent(tag.id(), k -> new ArrayList<>()).add(view);
                }
            }
        }

        LocalDateTime now = LocalDateTime.now();
        SiteSummaryView summary = new SiteSummaryView(
                articles.size(),
                allCategories.size(),
                allTags.size(),
                DATE_TIME_FORMATTER.format(now),
                DATE_FORMATTER.format(now)
        );

        return new SiteDataSnapshot(
                siteView,
                summary,
                navCategories,
                allCategories,
                categoryById,
                allTags,
                tagById,
                articles,
                articleById,
                articlesByCategoryBranch,
                articlesByTagId
        );
    }

    private ArticleView buildArticleView(CmsArticle a,
                                         Map<String, CategoryView> categoryById,
                                         Map<String, TagView> tagById,
                                         boolean exportMedia,
                                         Path stagingDir,
                                         Set<String> usedSegments) {
        return buildArticleView(a, categoryById, tagById, exportMedia, stagingDir, usedSegments, List.of(), new HashMap<>());
    }

    private ArticleView buildArticleView(CmsArticle a,
                                         Map<String, CategoryView> categoryById,
                                         Map<String, TagView> tagById,
                                         boolean exportMedia,
                                         Path stagingDir,
                                         Set<String> usedSegments,
                                         List<CmsArticleFile> attachedFiles,
                                         Map<String, String> exportedMediaCache) {
        String segment = resolveArticleFileSegment(a, usedSegments);
        CategoryView cat = StringUtils.hasText(a.getCategoryId()) ? categoryById.get(a.getCategoryId()) : null;
        String coverPath = resolveMediaUrl(a.getCoverFileId(), "assets/default-cover.svg", exportMedia, stagingDir, exportedMediaCache);

        List<TagView> tags = new ArrayList<>();
        if (a.getTags() != null) {
            for (CmsTag t : a.getTags()) {
                TagView tv = tagById.get(t.getId());
                if (tv != null) {
                    tags.add(tv);
                } else {
                    tags.add(new TagView(t.getId(), t.getTagName(), firstNonBlank(t.getTagColor(), "#2563eb"),
                            t.getUseCount() != null ? t.getUseCount() : 0, 1, "tag/" + t.getId() + ".html"));
                }
            }
        }

        List<AttachmentView> attachments = new ArrayList<>();
        if (attachedFiles != null) {
            for (CmsArticleFile af : attachedFiles) {
                SysFile sf = af.getFile();
                if (sf == null && StringUtils.hasText(af.getFileId())) {
                    sf = sysFileService.getById(af.getFileId());
                }
                if (sf == null || (sf.getDelFlag() != null && sf.getDelFlag() != 0)) {
                    continue;
                }
                String relPath = exportMedia
                        ? exportAttachmentFile(sf, stagingDir)
                        : "/api/public/cms/media/" + sf.getId() + "?download=true";
                if (relPath != null) {
                    attachments.add(new AttachmentView(
                            sf.getId(),
                            sf.getFileName(),
                            sf.getFileExt(),
                            formatBytes(sf.getFileSize()),
                            relPath
                    ));
                }
            }
        }

        String processedContent = processArticleContentForRender(a.getContent(), exportMedia, stagingDir, exportedMediaCache);
        LocalDateTime pub = a.getPublishTime() != null ? a.getPublishTime() : (a.getCreateTime() != null ? a.getCreateTime() : LocalDateTime.now());
        int plainLen = Jsoup.parse(Objects.requireNonNullElse(a.getContent(), "")).text().length();
        int readingMinutes = Math.max(1, (plainLen + 399) / 400);

        return new ArticleView(
                a.getId(),
                a.getTitle(),
                a.getSlug(),
                a.getAuthor(),
                a.getSummary(),
                processedContent,
                coverPath,
                cat,
                tags,
                attachments,
                a.getViewCount() != null ? a.getViewCount() : 0,
                a.getLikeCount() != null ? a.getLikeCount() : 0,
                DATE_FORMATTER.format(pub),
                DATE_TIME_FORMATTER.format(pub),
                RFC822_FORMATTER.format(pub.atOffset(ZoneOffset.ofHours(8))),
                readingMinutes,
                Boolean.TRUE.equals(a.getIsTop()),
                Boolean.TRUE.equals(a.getIsRecommend()),
                a.getSource(),
                a.getSeoKeywords(),
                a.getSeoDescription(),
                "article/" + segment + ".html"
        );
    }

    private String processArticleContentForRender(String content,
                                                  boolean exportMedia,
                                                  Path stagingDir,
                                                  Map<String, String> exportedMediaCache) {
        if (!StringUtils.hasText(content)) {
            return "";
        }
        if (!exportMedia) {
            return content;
        }
        Document doc = Jsoup.parseBodyFragment(content);
        doc.outputSettings().prettyPrint(false);

        for (Element img : doc.select("img[src]")) {
            String src = img.attr("src");
            String fileId = extractMediaFileId(src, img.attr("data-cms-file-id"));
            if (StringUtils.hasText(fileId)) {
                String exported = exportMediaFile(fileId, stagingDir, exportedMediaCache);
                if (exported != null) {
                    img.attr("src", BASE_PATH_TOKEN + exported);
                }
            }
        }
        for (Element link : doc.select("a[href]")) {
            String href = link.attr("href");
            String fileId = extractMediaFileId(href, null);
            if (StringUtils.hasText(fileId)) {
                String exported = exportMediaFile(fileId, stagingDir, exportedMediaCache);
                if (exported != null) {
                    link.attr("href", BASE_PATH_TOKEN + exported);
                }
            }
        }
        return doc.body().html();
    }

    private String extractMediaFileId(String url, String dataAttrId) {
        if (StringUtils.hasText(dataAttrId)) {
            return dataAttrId.trim();
        }
        if (!StringUtils.hasText(url)) {
            return null;
        }
        Matcher matcher = PUBLIC_MEDIA_URL_PATTERN.matcher(url);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return null;
    }

    private String resolveMediaUrl(String fileId,
                                   String fallbackAssetPath,
                                   boolean exportMedia,
                                   Path stagingDir,
                                   Map<String, String> exportedMediaCache) {
        if (!StringUtils.hasText(fileId)) {
            return fallbackAssetPath;
        }
        if (!exportMedia) {
            return "/api/public/cms/media/" + fileId.trim();
        }
        String exported = exportMediaFile(fileId.trim(), stagingDir, exportedMediaCache);
        return exported != null ? exported : fallbackAssetPath;
    }

    private String exportMediaFile(String fileId, Path stagingDir, Map<String, String> exportedMediaCache) {
        if (exportedMediaCache.containsKey(fileId)) {
            return exportedMediaCache.get(fileId);
        }
        try {
            SysFile sysFile = sysFileService.getById(fileId);
            if (sysFile == null || (sysFile.getDelFlag() != null && sysFile.getDelFlag() != 0)) {
                return null;
            }
            String ext = StringUtils.hasText(sysFile.getFileExt())
                    ? sysFile.getFileExt().trim().replaceAll("[^a-zA-Z0-9._-]", "")
                    : inferExt(sysFile.getFileName(), "bin");
            String fileName = fileId + "." + ext;
            Path mediaDir = stagingDir.resolve("assets").resolve("media");
            Files.createDirectories(mediaDir);
            Path target = mediaDir.resolve(fileName);
            try (InputStream in = fileManagerService.load(fileId)) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            String rel = "assets/media/" + fileName;
            exportedMediaCache.put(fileId, rel);
            return rel;
        } catch (Exception e) {
            log.warn("静态发布导出媒体文件失败（fileId={}）: {}", fileId, e.getMessage());
            return null;
        }
    }

    private String exportAttachmentFile(SysFile sysFile, Path stagingDir) {
        try {
            String safeName = sanitizeFilename(firstNonBlank(sysFile.getFileName(), sysFile.getId() + ".bin"));
            String uniqueName = sysFile.getId() + "-" + safeName;
            Path attachDir = stagingDir.resolve("assets").resolve("attachments");
            Files.createDirectories(attachDir);
            Path target = attachDir.resolve(uniqueName);
            try (InputStream in = fileManagerService.load(sysFile.getId())) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return "assets/attachments/" + uniqueName;
        } catch (Exception e) {
            log.warn("静态发布导出附件失败（fileId={}）: {}", sysFile.getId(), e.getMessage());
            return null;
        }
    }

    private Map<String, List<CmsArticleFile>> loadArticleFilesMap(List<CmsArticle> articles) {
        Map<String, List<CmsArticleFile>> result = new HashMap<>();
        if (articles == null || articles.isEmpty()) {
            return result;
        }
        List<String> articleIds = articles.stream().map(CmsArticle::getId).toList();
        CmsArticleFileTableDef af = CmsArticleFileTableDef.CMS_ARTICLE_FILE;
        List<CmsArticleFile> files = articleFileMapper.selectListByQuery(
                QueryWrapper.create()
                        .where(af.ARTICLE_ID.in(articleIds))
                        .and(af.DEL_FLAG.eq(0))
                        .orderBy(af.SORT_ORDER, true)
                        .orderBy(af.CREATE_TIME, true)
        );
        if (files == null || files.isEmpty()) {
            return result;
        }
        RelationManager.queryRelations(articleFileMapper, files);
        for (CmsArticleFile f : files) {
            result.computeIfAbsent(f.getArticleId(), k -> new ArrayList<>()).add(f);
        }
        return result;
    }

    // ==================== Thymeleaf 引擎与辅助工具 ====================

    private SpringTemplateEngine createTemplateEngine(String effectiveTheme, Path rootDir, String overrideTemplateName, String overrideContent) {
        SpringTemplateEngine engine = new SpringTemplateEngine();

        if (StringUtils.hasText(overrideTemplateName) && overrideContent != null) {
            final String targetTpl = overrideTemplateName;
            StringTemplateResolver delegate = new StringTemplateResolver();
            delegate.setTemplateMode(TemplateMode.HTML);
            delegate.setCacheable(false);
            ITemplateResolver overrideResolver = new ITemplateResolver() {
                @Override
                public String getName() {
                    return "CmsPreviewOverrideResolver";
                }

                @Override
                public Integer getOrder() {
                    return 0;
                }

                @Override
                public TemplateResolution resolveTemplate(
                        IEngineConfiguration configuration,
                        String ownerTemplate,
                        String template,
                        Map<String, Object> templateResolutionAttributes) {
                    if (!targetTpl.equals(template)) {
                        return null;
                    }
                    return delegate.resolveTemplate(configuration, ownerTemplate, overrideContent, templateResolutionAttributes);
                }
            };
            engine.addTemplateResolver(overrideResolver);
        }

        FileTemplateResolver fileResolver = new FileTemplateResolver();
        fileResolver.setOrder(1);
        fileResolver.setPrefix(rootDir.toAbsolutePath().normalize() + File.separator);
        fileResolver.setSuffix(".html");
        fileResolver.setTemplateMode(TemplateMode.HTML);
        fileResolver.setCharacterEncoding("UTF-8");
        fileResolver.setCacheable(false);
        fileResolver.setCheckExistence(true);
        engine.addTemplateResolver(fileResolver);

        String fallbackTheme = isBuiltinTheme(effectiveTheme) ? effectiveTheme : defaultThemeCode();
        ClassLoaderTemplateResolver cpResolver = new ClassLoaderTemplateResolver();
        cpResolver.setOrder(2);
        cpResolver.setPrefix("cms-themes/" + fallbackTheme + "/");
        cpResolver.setSuffix(".html");
        cpResolver.setTemplateMode(TemplateMode.HTML);
        cpResolver.setCharacterEncoding("UTF-8");
        cpResolver.setCacheable(false);
        cpResolver.setCheckExistence(true);
        engine.addTemplateResolver(cpResolver);

        return engine;
    }

    private Context baseContext(SiteDataSnapshot snapshot,
                                String basePath,
                                String pageTitle,
                                String pageDescription,
                                String pageKeywords,
                                String activeNavCode) {
        Context ctx = new Context(Locale.CHINA);
        ctx.setVariable("site", snapshot.site);
        ctx.setVariable("siteStats", snapshot.summary);
        ctx.setVariable("navCategories", snapshot.navCategories);
        ctx.setVariable("allCategories", snapshot.allCategories);
        ctx.setVariable("allTags", snapshot.allTags);
        ctx.setVariable("basePath", basePath);
        ctx.setVariable("pageTitle", pageTitle);
        ctx.setVariable("pageDescription", pageDescription);
        ctx.setVariable("pageKeywords", pageKeywords);
        ctx.setVariable("activeNavCode", activeNavCode);
        ctx.setVariable("cms", new CmsTplHelper());
        return ctx;
    }

    private List<ArticleView> findRelatedArticles(SiteDataSnapshot snapshot, ArticleView current) {
        if (current.category() == null) {
            return snapshot.articles.stream()
                    .filter(a -> !a.id().equals(current.id()))
                    .limit(4)
                    .toList();
        }
        return snapshot.articlesByCategoryBranch
                .getOrDefault(current.category().id(), List.of())
                .stream()
                .filter(a -> !a.id().equals(current.id()))
                .limit(4)
                .toList();
    }

    private PaginationView buildPagination(String categoryCode, int currentPage, int totalPages, int totalItems) {
        List<PageLinkView> links = new ArrayList<>();
        for (int i = 1; i <= totalPages; i++) {
            links.add(new PageLinkView(i, categoryPageRelPath(categoryCode, i), i == currentPage));
        }
        return new PaginationView(
                currentPage,
                totalPages,
                totalItems,
                currentPage > 1,
                currentPage < totalPages,
                currentPage > 1 ? categoryPageRelPath(categoryCode, currentPage - 1) : null,
                currentPage < totalPages ? categoryPageRelPath(categoryCode, currentPage + 1) : null,
                links
        );
    }

    private static String categoryPageRelPath(String categoryCode, int pageNum) {
        if (pageNum <= 1) {
            return "category/" + categoryCode + "/index.html";
        }
        return "category/" + categoryCode + "/page/" + pageNum + "/index.html";
    }

    private String buildSearchIndexJson(SiteDataSnapshot snapshot) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (ArticleView art : snapshot.articles) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", art.id());
            row.put("title", art.title());
            row.put("summary", Objects.requireNonNullElse(art.summary(), ""));
            row.put("author", Objects.requireNonNullElse(art.author(), ""));
            row.put("categoryCode", art.category() != null ? art.category().categoryCode() : "");
            row.put("categoryName", art.category() != null ? art.category().categoryName() : "");
            row.put("tagIds", art.tags().stream().map(TagView::id).toList());
            row.put("tagNames", art.tags().stream().map(TagView::tagName).toList());
            row.put("coverPath", art.coverPath());
            row.put("relativePath", art.relativePath());
            row.put("publishTimeText", art.publishTimeText());
            row.put("viewCount", art.viewCount());
            rows.add(row);
        }
        try {
            return OBJECT_MAPPER.writeValueAsString(rows);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<FooterGroupView> parseFooterGroups(String footerLinksJson) {
        if (!StringUtils.hasText(footerLinksJson)) {
            return List.of();
        }
        try {
            return OBJECT_MAPPER.readValue(footerLinksJson, new TypeReference<>() {});
        } catch (Exception e) {
            log.warn("解析站点 footerLinksJson 失败，已降级为空列表: {}", e.getMessage());
            return List.of();
        }
    }

    private void copyThemeAssets(String effectiveTheme, Path rootDir, Path targetAssetsDir) throws IOException {
        Files.createDirectories(targetAssetsDir);
        // 1. 先释放对应内置主题（自定义主题则回退 default）assets 作为基础兜底
        String themeName = isBuiltinTheme(effectiveTheme) ? effectiveTheme : defaultThemeCode();
        String marker = "cms-themes/" + themeName + "/assets/";
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        for (Resource res : resolver.getResources("classpath*:" + marker + "**")) {
            if (!res.exists() || !res.isReadable()) {
                continue;
            }
            String urlStr = res.getURL().toString();
            int idx = urlStr.indexOf(marker);
            if (idx < 0) {
                continue;
            }
            String rel = urlStr.substring(idx + marker.length());
            if (!StringUtils.hasText(rel) || rel.endsWith("/")) {
                continue;
            }
            Path dest = targetAssetsDir.resolve(rel).normalize();
            if (!dest.startsWith(targetAssetsDir)) {
                continue;
            }
            Files.createDirectories(dest.getParent());
            try (InputStream in = res.getInputStream()) {
                Files.copy(in, dest, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        // 2. 用工作区修改后的 assets 覆盖
        Path workspaceAssets = rootDir.resolve("assets");
        if (Files.exists(workspaceAssets) && Files.isDirectory(workspaceAssets)) {
            copyDirectory(workspaceAssets, targetAssetsDir);
        }
    }

    private boolean hasAnyTemplateFile(Path rootDir) throws IOException {
        try (var stream = Files.walk(rootDir, 3)) {
            return stream.anyMatch(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".html"));
        }
    }

    private String resolvePreviewType(String previewType, String normalizedPath) {
        if (StringUtils.hasText(previewType)) {
            return previewType.trim().toUpperCase(Locale.ROOT);
        }
        String lower = normalizedPath.toLowerCase(Locale.ROOT);
        if (lower.endsWith("article.html")) return "ARTICLE";
        if (lower.endsWith("category.html")) return "CATEGORY";
        if (lower.endsWith("page.html")) return "PAGE";
        if (lower.endsWith("tags.html")) return "TAGS";
        if (lower.endsWith("tag.html")) return "TAG";
        if (lower.endsWith("search.html")) return "SEARCH";
        if (lower.endsWith("404.html")) return "404";
        return "INDEX";
    }

    private String stripHtmlSuffix(String path) {
        if (path.endsWith(".html")) {
            return path.substring(0, path.length() - 5);
        }
        return path;
    }

    private String injectInlineStyle(String html, String cssContent) {
        if (!StringUtils.hasText(cssContent)) {
            return html;
        }
        String safeCss = cssContent.replace("</style>", "<\\/style>");
        String styleTag = "<style id=\"cms-live-preview-css\">\n" + safeCss + "\n</style>\n</head>";
        if (html.contains("</head>")) {
            return html.replace("</head>", styleTag);
        }
        return styleTag + html;
    }

    private String injectInlineScript(String html, String jsContent) {
        if (!StringUtils.hasText(jsContent)) {
            return html;
        }
        String safeJs = jsContent.replace("</script>", "<\\/script>");
        String scriptTag = "<script>\n" + safeJs + "\n</script>\n</body>";
        if (html.contains("</body>")) {
            return html.replace("</body>", scriptTag);
        }
        return html + scriptTag;
    }

    private String wrapSvgPreview(String svgContent) {
        return """
                <!DOCTYPE html>
                <html lang="zh-CN">
                <head><meta charset="UTF-8"><title>SVG 预览</title>
                <style>
                body { margin: 0; min-height: 100vh; display: grid; place-items: center;
                       background: repeating-conic-gradient(#f1f5f9 0% 25%, #ffffff 0% 50%) 50% / 24px 24px;
                       font-family: sans-serif; }
                .box { max-width: 820px; width: 90%; padding: 32px; background: #fff; border-radius: 16px;
                       box-shadow: 0 12px 32px rgba(15,23,42,.08); display: flex; justify-content: center; }
                svg { max-width: 100%; height: auto; }
                </style></head>
                <body><div class="box">""" + Objects.requireNonNullElse(svgContent, "") + "</div></body></html>";
    }

    private String wrapJsonPreview(String jsonContent) {
        String escaped = Objects.requireNonNullElse(jsonContent, "")
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
        return """
                <!DOCTYPE html>
                <html lang="zh-CN">
                <head><meta charset="UTF-8"><title>主题配置预览</title>
                <style>
                body { margin: 0; min-height: 100vh; padding: 32px; background: #0f172a; color: #e2e8f0;
                       font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; box-sizing: border-box; }
                .card { max-width: 760px; margin: 0 auto; background: #162038; border: 1px solid #334155;
                        border-radius: 12px; padding: 24px; overflow-x: auto; }
                .title { margin: 0 0 12px; font-size: 13px; color: #38bdf8; letter-spacing: 0.08em; }
                pre { margin: 0; font-size: 13.5px; line-height: 1.7; white-space: pre-wrap; }
                </style></head>
                <body><div class="card"><div class="title">THEME METADATA (theme.json)</div><pre>""" + escaped + "</pre></div></body></html>";
    }

    private String defaultThemeCode() {
        return StringUtils.hasText(cmsTemplateProperties.getDefaultTheme())
                ? cmsTemplateProperties.getDefaultTheme().trim()
                : "default";
    }

    private String normalizeThemeCodeOrDefault(String themeCode) {
        if (!StringUtils.hasText(themeCode)) {
            return defaultThemeCode();
        }
        String trimmed = themeCode.trim();
        if (!THEME_CODE_PATTERN.matcher(trimmed).matches()) {
            throw new BusinessException(400, "非法的主题编码: " + themeCode);
        }
        return trimmed;
    }

    private String resolveArticleFileSegment(CmsArticle article, Set<String> usedSegments) {
        String candidate = article.getId();
        if (StringUtils.hasText(article.getSlug())) {
            String cleaned = article.getSlug().trim().replaceAll("[^a-zA-Z0-9_-]", "-");
            if (!cleaned.isBlank() && !usedSegments.contains(cleaned)) {
                candidate = cleaned;
            }
        }
        usedSegments.add(candidate);
        return candidate;
    }

    private void copyDirectory(Path sourceRoot, Path targetRoot) throws IOException {
        Files.walkFileTree(sourceRoot, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Files.createDirectories(targetRoot.resolve(sourceRoot.relativize(dir)));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.copy(file, targetRoot.resolve(sourceRoot.relativize(file)), StandardCopyOption.REPLACE_EXISTING);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private void moveDirectory(Path sourceDir, Path targetDir) throws IOException {
        try {
            Files.move(sourceDir, targetDir, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            copyDirectory(sourceDir, targetDir);
            deleteIfExists(sourceDir);
        }
    }

    private void zipDirectory(Path sourceDir, Path zipFile) {
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(zipFile), StandardCharsets.UTF_8)) {
            Files.walk(sourceDir)
                    .filter(Files::isRegularFile)
                    .sorted()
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
            throw new IllegalStateException("打包静态站点失败: " + zipFile, e.getCause());
        } catch (IOException e) {
            throw new IllegalStateException("创建静态站点压缩包失败: " + zipFile, e);
        }
    }

    private int countFiles(Path dir) throws IOException {
        try (var stream = Files.walk(dir)) {
            return (int) stream.filter(Files::isRegularFile).count();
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
            throw new IllegalStateException("清理目录失败: " + path, e);
        }
    }

    private void writeHtml(Path outputFile, String content) throws IOException {
        Files.createDirectories(outputFile.getParent());
        Files.writeString(outputFile, Objects.requireNonNullElse(content, ""), StandardCharsets.UTF_8);
    }

    private Path cmsOutputRootDir() {
        return Path.of(cmsRenderProperties.getOutputDir()).toAbsolutePath().normalize();
    }

    private Path publishRootDir() {
        return Path.of(cmsTemplateProperties.getPublishDir()).toAbsolutePath().normalize();
    }

    private Path resolvePackageDir(Path publishRoot) {
        Path parent = publishRoot.getParent();
        return parent == null ? publishRoot.resolve("site-packages") : parent.resolve("site-packages");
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

    private static String normalizePrefix(String prefix) {
        String normalized = StringUtils.hasText(prefix) ? prefix.trim() : "/static/cms-pages";
        if (!normalized.startsWith("/")) {
            normalized = "/" + normalized;
        }
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }

    private static String normalizeSiteExternalBase(String siteUrl) {
        if (!StringUtils.hasText(siteUrl)) {
            return "./";
        }
        String trimmed = siteUrl.trim();
        return trimmed.endsWith("/") ? trimmed : trimmed + "/";
    }

    private static void appendSitemapUrl(StringBuilder sb, String loc, String lastmod, String priority) {
        sb.append("  <url><loc>").append(escapeXml(loc)).append("</loc>");
        if (StringUtils.hasText(lastmod)) {
            sb.append("<lastmod>").append(escapeXml(lastmod)).append("</lastmod>");
        }
        sb.append("<priority>").append(priority).append("</priority></url>\n");
    }

    private static String escapeXml(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    private static String firstNonBlank(String... candidates) {
        if (candidates == null) {
            return "";
        }
        for (String c : candidates) {
            if (StringUtils.hasText(c)) {
                return c.trim();
            }
        }
        return "";
    }

    private static String inferExt(String fileName, String defaultExt) {
        if (!StringUtils.hasText(fileName)) {
            return defaultExt;
        }
        int dot = fileName.lastIndexOf('.');
        if (dot >= 0 && dot + 1 < fileName.length()) {
            String ext = fileName.substring(dot + 1).replaceAll("[^a-zA-Z0-9._-]", "");
            if (!ext.isEmpty()) {
                return ext;
            }
        }
        return defaultExt;
    }

    private static String sanitizeFilename(String fileName) {
        return fileName.replaceAll("[^a-zA-Z0-9._\\-\\u4e00-\\u9fa5]", "_");
    }

    private static String formatBytes(Long size) {
        if (size == null || size <= 0) {
            return "0 B";
        }
        if (size < 1024) {
            return size + " B";
        }
        if (size < 1024 * 1024) {
            return String.format(Locale.ROOT, "%.1f KB", size / 1024.0);
        }
        return String.format(Locale.ROOT, "%.2f MB", size / (1024.0 * 1024.0));
    }

    // ==================== 模板上下文视图模型 ====================

    public static final class CmsTplHelper {
        public String url(String basePath, String path) {
            if (!StringUtils.hasText(path)) {
                return basePath != null ? basePath : "./";
            }
            String trimmed = path.trim();
            if (trimmed.startsWith("http://") || trimmed.startsWith("https://")
                    || trimmed.startsWith("//") || trimmed.startsWith("/")
                    || trimmed.startsWith("#") || trimmed.startsWith("data:")
                    || trimmed.startsWith("mailto:") || trimmed.startsWith("tel:")) {
                return trimmed;
            }
            return (basePath != null ? basePath : "./") + trimmed;
        }

        public String resolveContent(String html, String basePath) {
            if (!StringUtils.hasText(html)) {
                return "";
            }
            return html.replace(BASE_PATH_TOKEN, basePath != null ? basePath : "./");
        }
    }

    public record SiteView(
            String siteName,
            String siteSubtitle,
            String siteUrl,
            String logoUrl,
            String faviconUrl,
            String seoKeywords,
            String seoDescription,
            String copyright,
            String icpNumber,
            String themeColor,
            int pageSize,
            String heroTitle,
            String heroSubtitle,
            String heroCtaText,
            String heroCtaUrl,
            List<FooterGroupView> footerGroups
    ) {}

    public record FooterGroupView(String title, List<FooterLinkView> links) {}

    public record FooterLinkView(String label, String url) {}

    public record SiteSummaryView(
            int articleCount,
            int categoryCount,
            int tagCount,
            String publishedAt,
            String publishedAtDate
    ) {}

    public record CategoryView(
            String id,
            String parentId,
            String categoryName,
            String categoryCode,
            String description,
            String coverUrl,
            String templateName,
            String relativePath,
            String rootCode,
            int articleCount,
            CategoryView parent,
            List<CategoryView> children
    ) {}

    public record TagView(
            String id,
            String tagName,
            String tagColor,
            int useCount,
            int publishedCount,
            String relativePath
    ) {}

    public record AttachmentView(
            String id,
            String fileName,
            String fileExt,
            String fileSizeText,
            String relPath
    ) {}

    public record ArticleView(
            String id,
            String title,
            String slug,
            String author,
            String summary,
            String content,
            String coverPath,
            CategoryView category,
            List<TagView> tags,
            List<AttachmentView> attachments,
            int viewCount,
            int likeCount,
            String publishTimeText,
            String publishDateTimeText,
            String rfc822Date,
            int readingMinutes,
            boolean top,
            boolean recommend,
            String source,
            String seoKeywords,
            String seoDescription,
            String relativePath
    ) {}

    public record CategorySectionView(CategoryView category, List<ArticleView> articles) {}

    public record PaginationView(
            int currentPage,
            int totalPages,
            int totalItems,
            boolean hasPrev,
            boolean hasNext,
            String prevRelPath,
            String nextRelPath,
            List<PageLinkView> pages
    ) {}

    public record PageLinkView(int number, String relPath, boolean current) {}

    private record SiteDataSnapshot(
            SiteView site,
            SiteSummaryView summary,
            List<CategoryView> navCategories,
            List<CategoryView> allCategories,
            Map<String, CategoryView> categoryById,
            List<TagView> allTags,
            Map<String, TagView> tagById,
            List<ArticleView> articles,
            Map<String, ArticleView> articleById,
            Map<String, List<ArticleView>> articlesByCategoryBranch,
            Map<String, List<ArticleView>> articlesByTagId
    ) {}
}
