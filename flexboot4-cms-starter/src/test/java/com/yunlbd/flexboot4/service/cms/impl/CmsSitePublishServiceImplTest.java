package com.yunlbd.flexboot4.service.cms.impl;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.yunlbd.flexboot4.config.CmsRenderProperties;
import com.yunlbd.flexboot4.config.CmsTemplateProperties;
import com.yunlbd.flexboot4.entity.cms.ArticleStatusEnum;
import com.yunlbd.flexboot4.entity.cms.CmsArticle;
import com.yunlbd.flexboot4.entity.cms.CmsArticleFile;
import com.yunlbd.flexboot4.entity.cms.CmsCategory;
import com.yunlbd.flexboot4.entity.cms.CmsSite;
import com.yunlbd.flexboot4.entity.cms.CmsTag;
import com.yunlbd.flexboot4.entity.cms.CmsTemplatePublishRecord;
import com.yunlbd.flexboot4.entity.sys.SysFile;
import com.yunlbd.flexboot4.mapper.CmsArticleFileMapper;
import com.yunlbd.flexboot4.mapper.CmsArticleMapper;
import com.yunlbd.flexboot4.mapper.CmsCategoryMapper;
import com.yunlbd.flexboot4.mapper.CmsTagMapper;
import com.yunlbd.flexboot4.service.cms.CmsSiteService;
import com.yunlbd.flexboot4.service.cms.CmsTemplatePublishRecordService;
import com.yunlbd.flexboot4.service.cms.CmsTemplateService;
import com.yunlbd.flexboot4.service.sys.FileManagerService;
import com.yunlbd.flexboot4.service.sys.SysFileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

class CmsSitePublishServiceImplTest {

    @TempDir
    Path tempDir;

    private Path templateRootDir;
    private Path outputRootDir;
    private Path publishRootDir;

    private CmsSiteService siteService;
    private CmsCategoryMapper categoryMapper;
    private CmsArticleMapper articleMapper;
    private CmsTagMapper tagMapper;
    private CmsArticleFileMapper articleFileMapper;
    private CmsTemplatePublishRecordService publishRecordService;
    private SysFileService sysFileService;
    private FileManagerService fileManagerService;

    private CmsSitePublishServiceImpl sitePublishService;

    @BeforeEach
    void setUp() {
        templateRootDir = tempDir.resolve("templates/default");
        outputRootDir = tempDir.resolve("cms-pages");
        publishRootDir = outputRootDir.resolve("site-published");

        CmsTemplateProperties templateProperties = new CmsTemplateProperties();
        templateProperties.setRootDir(templateRootDir.toString());
        templateProperties.setPublishDir(publishRootDir.toString());
        templateProperties.setAutoInitDefaultTheme(true);
        templateProperties.setDefaultTheme("default");

        CmsRenderProperties renderProperties = new CmsRenderProperties();
        renderProperties.setOutputDir(outputRootDir.toString());
        renderProperties.setUrlPrefix("/static/cms-pages");

        siteService = Mockito.mock(CmsSiteService.class);
        categoryMapper = Mockito.mock(CmsCategoryMapper.class);
        articleMapper = Mockito.mock(CmsArticleMapper.class);
        tagMapper = Mockito.mock(CmsTagMapper.class);
        articleFileMapper = Mockito.mock(CmsArticleFileMapper.class);
        publishRecordService = Mockito.mock(CmsTemplatePublishRecordService.class);
        sysFileService = Mockito.mock(SysFileService.class);
        fileManagerService = Mockito.mock(FileManagerService.class);

        when(publishRecordService.save(any())).thenAnswer(inv -> {
            CmsTemplatePublishRecord record = inv.getArgument(0);
            if (record.getId() == null) {
                record.setId("pub-1");
            }
            return true;
        });

        sitePublishService = new CmsSitePublishServiceImpl(
                templateProperties,
                renderProperties,
                siteService,
                categoryMapper,
                articleMapper,
                tagMapper,
                articleFileMapper,
                publishRecordService,
                sysFileService,
                fileManagerService
        );
    }

    @Test
    void shouldBuildFullStaticSiteWithPaginationMediaAttachmentsSearchAndZip() throws Exception {
        CmsSite site = CmsSite.builder()
                .id("cms_site_default")
                .siteName("测试静态门户")
                .siteSubtitle("测试副标题")
                .themeColor("#2563eb")
                .pageSize(1)
                .heroTitle("Hero 标题")
                .heroSubtitle("Hero 副标题")
                .heroCtaText("探索")
                .heroCtaUrl("category/news/index.html")
                .footerLinksJson("[{\"title\":\"导航\",\"links\":[{\"label\":\"首页\",\"url\":\"index.html\"}]}]")
                .build();
        when(siteService.getOrCreateDefaultSite()).thenReturn(site);

        CmsCategory newsCat = CmsCategory.builder()
                .id("cat_news")
                .categoryName("新闻中心")
                .categoryCode("news")
                .description("新闻栏目")
                .sortOrder(1)
                .status(1)
                .showInNav(true)
                .templateName("category.html")
                .build();
        CmsCategory aboutCat = CmsCategory.builder()
                .id("cat_about")
                .categoryName("关于我们")
                .categoryCode("about")
                .description("关于单页")
                .sortOrder(2)
                .status(1)
                .showInNav(true)
                .templateName("page.html")
                .build();
        when(categoryMapper.selectListByQuery(any(QueryWrapper.class))).thenReturn(List.of(newsCat, aboutCat));

        CmsTag tag = CmsTag.builder().id("tag_1").tagName("Java 25").tagColor("#2563eb").useCount(2).build();
        when(tagMapper.selectListByQuery(any(QueryWrapper.class))).thenReturn(List.of(tag));

        CmsArticle a1 = CmsArticle.builder()
                .id("art_1")
                .title("第一篇新闻")
                .slug("first-news")
                .categoryId("cat_news")
                .author("编辑")
                .summary("摘要1")
                .content("<h2>小节</h2><p>正文中图片：<img src=\"/api/public/cms/media/img_1\" alt=\"pic\"></p>")
                .coverFileId("img_1")
                .status(ArticleStatusEnum.PUBLISHED.name())
                .publishTime(LocalDateTime.now().minusDays(1))
                .isTop(true)
                .isRecommend(true)
                .viewCount(10)
                .tags(List.of(tag))
                .build();
        CmsArticle a2 = CmsArticle.builder()
                .id("art_2")
                .title("第二篇新闻")
                .categoryId("cat_news")
                .author("编辑")
                .summary("摘要2")
                .content("<p>第二篇正文</p>")
                .status(ArticleStatusEnum.PUBLISHED.name())
                .publishTime(LocalDateTime.now().minusDays(2))
                .isTop(false)
                .isRecommend(false)
                .viewCount(5)
                .tags(List.of(tag))
                .build();
        CmsArticle aboutPage = CmsArticle.builder()
                .id("art_about")
                .title("公司介绍")
                .slug("about-us")
                .categoryId("cat_about")
                .author("团队")
                .summary("介绍摘要")
                .content("<p>公司介绍正文</p>")
                .status(ArticleStatusEnum.PUBLISHED.name())
                .publishTime(LocalDateTime.now().minusDays(3))
                .build();

        when(articleMapper.selectListByQuery(any(QueryWrapper.class))).thenReturn(List.of(a1, a2, aboutPage));
        // 避免 RelationManager.queryRelations 在 mock mapper 上报错，若 RelationManager 调用 selectListByQuery 则返回空列表已足够
        CmsArticleFile af = CmsArticleFile.builder()
                .id("af_1")
                .articleId("art_1")
                .fileId("doc_1")
                .sortOrder(1)
                .build();
        when(articleFileMapper.selectListByQuery(any(QueryWrapper.class))).thenReturn(List.of(af));
        when(articleMapper.updateByQuery(any(CmsArticle.class), any(QueryWrapper.class))).thenReturn(1);

        SysFile imgFile = SysFile.builder().id("img_1").fileName("hero.svg").fileExt("svg").mimeType("image/svg+xml").fileSize(42L).delFlag(0).build();
        SysFile docFile = SysFile.builder().id("doc_1").fileName("guide.md").fileExt("md").mimeType("text/markdown").fileSize(18L).delFlag(0).build();
        when(sysFileService.getById("img_1")).thenReturn(imgFile);
        when(sysFileService.getById("doc_1")).thenReturn(docFile);
        when(sysFileService.listByIds(anyList())).thenReturn(List.of(imgFile, docFile));

        when(fileManagerService.load("img_1")).thenAnswer(i -> new ByteArrayInputStream("<svg/>".getBytes(StandardCharsets.UTF_8)));
        when(fileManagerService.load("doc_1")).thenAnswer(i -> new ByteArrayInputStream("# Hello".getBytes(StandardCharsets.UTF_8)));

        CmsTemplateService.PublishResult result = sitePublishService.publishSite();

        assertEquals("SUCCESS", result.status());
        assertEquals("default", result.themeCode());
        assertEquals(3, result.articleCount());
        assertEquals(2, result.categoryCount());
        assertTrue(result.fileCount() >= 10);

        Path currentDir = publishRootDir.resolve("current");
        assertTrue(Files.exists(currentDir.resolve("index.html")));
        assertTrue(Files.exists(currentDir.resolve("category/news/index.html")));
        assertTrue(Files.exists(currentDir.resolve("category/news/page/2/index.html")));
        assertTrue(Files.exists(currentDir.resolve("category/about/index.html")));
        assertTrue(Files.exists(currentDir.resolve("article/first-news.html")));
        assertTrue(Files.exists(currentDir.resolve("article/art_2.html")));
        assertTrue(Files.exists(currentDir.resolve("tags/index.html")));
        assertTrue(Files.exists(currentDir.resolve("tag/tag_1.html")));
        assertTrue(Files.exists(currentDir.resolve("search/index.html")));
        assertTrue(Files.exists(currentDir.resolve("search-index.json")));
        assertTrue(Files.exists(currentDir.resolve("sitemap.xml")));
        assertTrue(Files.exists(currentDir.resolve("rss.xml")));
        assertTrue(Files.exists(currentDir.resolve("404.html")));
        assertTrue(Files.exists(currentDir.resolve("assets/media/img_1.svg")));
        assertTrue(Files.exists(currentDir.resolve("assets/attachments/doc_1-guide.md")));

        String articleHtml = Files.readString(currentDir.resolve("article/first-news.html"), StandardCharsets.UTF_8);
        assertTrue(articleHtml.contains("../assets/media/img_1.svg"));
        assertTrue(articleHtml.contains("../assets/attachments/doc_1-guide.md"));
        assertTrue(articleHtml.contains("第一篇新闻"));

        String searchJson = Files.readString(currentDir.resolve("search-index.json"), StandardCharsets.UTF_8);
        assertTrue(searchJson.contains("第一篇新闻"));
        assertTrue(searchJson.contains("article/first-news.html"));

        // 验证生成 ZIP 包完整
        Path packageDir = outputRootDir.resolve("site-packages");
        Path zipPath = Files.list(packageDir).filter(p -> p.toString().endsWith(".zip")).findFirst().orElse(null);
        assertNotNull(zipPath);
        try (ZipFile zf = new ZipFile(zipPath.toFile())) {
            assertNotNull(zf.getEntry("index.html"));
            assertNotNull(zf.getEntry("article/first-news.html"));
            assertNotNull(zf.getEntry("assets/media/img_1.svg"));
        }

        // 验证模板实时预览
        String livePreview = sitePublishService.renderTemplatePreview("index.html", Files.readString(templateRootDir.resolve("index.html")), "INDEX", null);
        assertTrue(livePreview.contains("测试静态门户"));
        assertTrue(livePreview.contains("第一篇新闻"));

        // 验证多主题初始化与切换构建（editorial 与 tech-dark）
        CmsTemplateService.PublishResult editorialResult = sitePublishService.publishSite("editorial");
        assertEquals("editorial", editorialResult.themeCode());
        assertTrue(Files.exists(templateRootDir.getParent().resolve("editorial/theme.json")));
        String editorialIndex = Files.readString(currentDir.resolve("index.html"), StandardCharsets.UTF_8);
        assertTrue(editorialIndex.contains("头版首页"));
        assertTrue(editorialIndex.contains("最新编目快讯"));

        CmsTemplateService.PublishResult darkResult = sitePublishService.publishSite("tech-dark");
        assertEquals("tech-dark", darkResult.themeCode());
        assertTrue(Files.exists(templateRootDir.getParent().resolve("tech-dark/theme.json")));
        String darkIndex = Files.readString(currentDir.resolve("index.html"), StandardCharsets.UTF_8);
        assertTrue(darkIndex.contains("data-theme=\"dark\""));
        assertTrue(darkIndex.contains("$ cms-ssg --theme=tech-dark --offline"));

        String editorialPreview = sitePublishService.renderTemplatePreview("editorial", "index.html", Files.readString(templateRootDir.getParent().resolve("editorial/index.html")), "INDEX", null);
        assertTrue(editorialPreview.contains("/preview/editorial/"));
        assertTrue(editorialPreview.contains("最新编目快讯"));
    }
}
