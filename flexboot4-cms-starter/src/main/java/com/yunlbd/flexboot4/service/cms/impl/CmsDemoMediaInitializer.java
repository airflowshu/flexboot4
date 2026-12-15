package com.yunlbd.flexboot4.service.cms.impl;

import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.update.UpdateChain;
import com.yunlbd.flexboot4.config.CmsDemoProperties;
import com.yunlbd.flexboot4.entity.cms.CmsArticle;
import com.yunlbd.flexboot4.entity.cms.CmsArticleFile;
import com.yunlbd.flexboot4.entity.cms.CmsTemplatePublishRecord;
import com.yunlbd.flexboot4.entity.cms.table.CmsArticleFileTableDef;
import com.yunlbd.flexboot4.entity.cms.table.CmsArticleTableDef;
import com.yunlbd.flexboot4.entity.cms.table.CmsTemplatePublishRecordTableDef;
import com.yunlbd.flexboot4.file.FileObject;
import com.yunlbd.flexboot4.mapper.CmsArticleFileMapper;
import com.yunlbd.flexboot4.mapper.CmsArticleMapper;
import com.yunlbd.flexboot4.mapper.CmsTemplatePublishRecordMapper;
import com.yunlbd.flexboot4.service.cms.CmsSitePublishService;
import com.yunlbd.flexboot4.service.sys.FileManagerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * CMS 演示媒体与初始静态站自动装配器（幂等）：
 * 为演示文章自动上传真实示例封面图片与示例附件，并在首次无发布记录时生成初始静态官网。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "cms.demo", name = "seed-media-enabled", havingValue = "true", matchIfMissing = true)
public class CmsDemoMediaInitializer {

    private final CmsDemoProperties cmsDemoProperties;
    private final CmsArticleMapper articleMapper;
    private final CmsArticleFileMapper articleFileMapper;
    private final CmsTemplatePublishRecordMapper publishRecordMapper;
    private final FileManagerService fileManagerService;
    private final CmsSitePublishService sitePublishService;

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        try {
            // 需在 MinioConfig.minioBucketInitializer（ApplicationRunner）建桶完成后再上传演示媒体
            sitePublishService.ensureDefaultThemeInitialized(false);
            boolean seededAny = seedDemoCovers();
            seededAny = seedDemoAttachments() || seededAny;

            if (cmsDemoProperties.isAutoPublishOnFirstBoot()) {
                long successCount = publishRecordMapper.selectCountByQuery(
                        QueryWrapper.create()
                                .where(CmsTemplatePublishRecordTableDef.CMS_TEMPLATE_PUBLISH_RECORD.STATUS.eq("SUCCESS"))
                                .and(CmsTemplatePublishRecordTableDef.CMS_TEMPLATE_PUBLISH_RECORD.DEL_FLAG.eq(0))
                );
                if (successCount == 0 || seededAny) {
                    sitePublishService.publishSite();
                    log.info("CMS 首次启动已自动构建默认静态门户网站");
                }
            }
        } catch (Exception e) {
            log.warn("CMS 演示媒体或首次静态网站初始化跳过: {}", e.getMessage());
        }
    }

    private boolean seedDemoCovers() {
        Map<String, CoverSpec> specs = Map.of(
                "cms_art_001", new CoverSpec("cover-cms-release.svg", buildCoverSvg("#1d4ed8", "#0284c7", "CMS v1.1 静态站点引擎", "数据驱动 · 离线交付 · 一键发布")),
                "cms_art_002", new CoverSpec("cover-kernel-arch.svg", buildCoverSvg("#0f766e", "#0ea5e9", "Kernel / Starter 边界治理", "契约解耦 · ArchUnit · 可演进底座")),
                "cms_art_005", new CoverSpec("cover-gov-portal.svg", buildCoverSvg("#4338ca", "#2563eb", "物理隔离政务门户实践", "纯离线架构 · 极速响应 · 安全合规")),
                "cms_art_008", new CoverSpec("cover-about-flexboot4.svg", buildCoverSvg("#1e293b", "#2563eb", "关于 FlexBoot4 底座", "Java 25 + Spring Boot 4 + Vue 3"))
        );

        boolean changed = false;
        for (Map.Entry<String, CoverSpec> entry : specs.entrySet()) {
            String articleId = entry.getKey();
            CmsArticle article = articleMapper.selectOneById(articleId);
            if (article == null || StringUtils.hasText(article.getCoverFileId())) {
                continue;
            }
            CoverSpec spec = entry.getValue();
            FileObject uploaded = fileManagerService.upload(
                    new InMemoryMultipartFile(spec.fileName(), "image/svg+xml", spec.svg().getBytes(StandardCharsets.UTF_8)),
                    "1",
                    "cms",
                    articleId
            );
            UpdateChain.of(articleMapper)
                    .set(CmsArticleTableDef.CMS_ARTICLE.COVER_FILE_ID, uploaded.id())
                    .where(CmsArticleTableDef.CMS_ARTICLE.ID.eq(articleId))
                    .update();
            changed = true;
        }
        return changed;
    }

    private boolean seedDemoAttachments() {
        boolean changed = false;
        changed = seedAttachmentIfEmpty(
                "cms_art_001",
                "FlexBoot4-CMS-静态建站指南.md",
                "text/markdown",
                """
                # FlexBoot4 CMS 静态建站使用指南

                1. 登录后台「内容管理 -> 站点设置」，配置网站名称、主题色与首页 Hero 标语。
                2. 在「栏目管理」维护二级导航栏目及单页/列表模板类型。
                3. 在「文章管理」使用 Tiptap 富文本编辑图文内容，上传封面与附件，审核或直接发布。
                4. 点击「一键发布静态站点」，生成可在线直接访问的静态网页及可离线部署的 ZIP 包。
                """.getBytes(StandardCharsets.UTF_8)
        ) || changed;

        changed = seedAttachmentIfEmpty(
                "cms_art_004",
                "FlexBoot4-双桶存储架构示意.svg",
                "image/svg+xml",
                buildCoverSvg("#0369a1", "#0f172a", "MinIO 双桶与静态自包含架构", "私有桶 HMAC 代理 + 公开桶只读反代 + 离线包镜像").getBytes(StandardCharsets.UTF_8)
        ) || changed;

        return changed;
    }

    private boolean seedAttachmentIfEmpty(String articleId, String fileName, String contentType, byte[] bytes) {
        CmsArticle article = articleMapper.selectOneById(articleId);
        if (article == null) {
            return false;
        }
        CmsArticleFileTableDef af = CmsArticleFileTableDef.CMS_ARTICLE_FILE;
        long count = articleFileMapper.selectCountByQuery(
                QueryWrapper.create()
                        .where(af.ARTICLE_ID.eq(articleId))
                        .and(af.DEL_FLAG.eq(0))
        );
        if (count > 0) {
            return false;
        }
        FileObject uploaded = fileManagerService.upload(
                new InMemoryMultipartFile(fileName, contentType, bytes),
                "1",
                "cms",
                articleId
        );
        CmsArticleFile rel = CmsArticleFile.builder()
                .articleId(articleId)
                .fileId(uploaded.id())
                .sortOrder(1)
                .remark("示例演示附件")
                .build();
        articleFileMapper.insert(rel);
        return true;
    }

    private static String buildCoverSvg(String colorStart, String colorEnd, String title, String subtitle) {
        return """
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1200 630" fill="none">
                  <defs>
                    <linearGradient id="g" x1="0" y1="0" x2="1200" y2="630" gradientUnits="userSpaceOnUse">
                      <stop offset="0%%" stop-color="%s"/>
                      <stop offset="100%%" stop-color="%s"/>
                    </linearGradient>
                  </defs>
                  <rect width="1200" height="630" fill="url(#g)"/>
                  <circle cx="980" cy="140" r="210" fill="#ffffff" fill-opacity="0.09"/>
                  <circle cx="190" cy="520" r="180" fill="#ffffff" fill-opacity="0.07"/>
                  <rect x="88" y="130" width="1024" height="370" rx="28" fill="#0f172a" fill-opacity="0.28" stroke="#ffffff" stroke-opacity="0.22"/>
                  <text x="140" y="290" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,PingFang SC,Microsoft YaHei,sans-serif" font-size="48" font-weight="700" fill="#ffffff">%s</text>
                  <text x="140" y="365" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,PingFang SC,Microsoft YaHei,sans-serif" font-size="24" fill="#e2e8f0">%s</text>
                  <text x="140" y="445" font-family="-apple-system,BlinkMacSystemFont,Segoe UI,PingFang SC,Microsoft YaHei,sans-serif" font-size="18" fill="#93c5fd">FlexBoot4 CMS Static Site Generator</text>
                </svg>
                """.formatted(colorStart, colorEnd, escapeXml(title), escapeXml(subtitle));
    }

    private static String escapeXml(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private record CoverSpec(String fileName, String svg) {
    }

    private record InMemoryMultipartFile(String filename, String contentType, byte[] content) implements MultipartFile {

        @Override
        public @NonNull String getName() {
            return "file";
        }

        @Override
        public String getOriginalFilename() {
            return filename;
        }

        @Override
        public String getContentType() {
            return contentType;
        }

        @Override
        public boolean isEmpty() {
            return content == null || content.length == 0;
        }

        @Override
        public long getSize() {
            return content == null ? 0L : content.length;
        }

        @Override
        public byte @NonNull [] getBytes() {
            return content != null ? content : new byte[0];
        }

        @Override
        public @NonNull InputStream getInputStream() {
            return new ByteArrayInputStream(getBytes());
        }

        @Override
        public void transferTo(@NonNull File dest) throws IOException {
            Files.write(dest.toPath(), getBytes());
        }

        @Override
        public void transferTo(@NonNull Path dest) throws IOException {
            Files.write(dest, getBytes());
        }
    }
}
