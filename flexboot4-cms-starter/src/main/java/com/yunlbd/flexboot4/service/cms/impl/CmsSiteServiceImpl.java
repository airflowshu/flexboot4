package com.yunlbd.flexboot4.service.cms.impl;

import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.relation.RelationManager;
import com.mybatisflex.core.update.UpdateChain;
import com.yunlbd.flexboot4.common.exception.BusinessException;
import com.yunlbd.flexboot4.dto.cms.CmsSiteUpdateReq;
import com.yunlbd.flexboot4.entity.cms.ArticleStatusEnum;
import com.yunlbd.flexboot4.entity.cms.CmsSite;
import com.yunlbd.flexboot4.entity.cms.CmsTemplatePublishRecord;
import com.yunlbd.flexboot4.entity.cms.table.CmsArticleFileTableDef;
import com.yunlbd.flexboot4.entity.cms.table.CmsArticleTableDef;
import com.yunlbd.flexboot4.entity.cms.table.CmsCategoryTableDef;
import com.yunlbd.flexboot4.entity.cms.table.CmsSiteTableDef;
import com.yunlbd.flexboot4.entity.cms.table.CmsTagTableDef;
import com.yunlbd.flexboot4.entity.cms.table.CmsTemplatePublishRecordTableDef;
import com.yunlbd.flexboot4.mapper.CmsArticleFileMapper;
import com.yunlbd.flexboot4.mapper.CmsArticleMapper;
import com.yunlbd.flexboot4.mapper.CmsCategoryMapper;
import com.yunlbd.flexboot4.mapper.CmsSiteMapper;
import com.yunlbd.flexboot4.mapper.CmsTagMapper;
import com.yunlbd.flexboot4.mapper.CmsTemplatePublishRecordMapper;
import com.yunlbd.flexboot4.service.cms.CmsSiteService;
import com.yunlbd.flexboot4.service.sys.impl.CacheableBaseServiceImpl;
import com.yunlbd.flexboot4.vo.cms.CmsSiteStatsVO;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@CacheConfig(cacheNames = "cmsSite")
public class CmsSiteServiceImpl extends CacheableBaseServiceImpl<CmsSiteMapper, CmsSite> implements CmsSiteService {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final Pattern THEME_CODE_PATTERN = Pattern.compile("^[a-zA-Z0-9][a-zA-Z0-9_-]{0,49}$");
    private static final String DEFAULT_FOOTER_LINKS = """
            [{"title":"快速导航","links":[{"label":"首页","url":"index.html"},{"label":"新闻动态","url":"category/news/index.html"},{"label":"技术专栏","url":"category/tech/index.html"}]},{"title":"资源中心","links":[{"label":"全部标签","url":"tags/index.html"},{"label":"站内搜索","url":"search/index.html"},{"label":"站点地图","url":"sitemap.xml"}]}]""";

    private final CmsCategoryMapper categoryMapper;
    private final CmsArticleMapper articleMapper;
    private final CmsTagMapper tagMapper;
    private final CmsArticleFileMapper articleFileMapper;
    private final CmsTemplatePublishRecordMapper publishRecordMapper;

    @Override
    public CmsSite getOrCreateDefaultSite() {
        CmsSite site = getMapper().selectOneById(DEFAULT_SITE_ID);
        if (site == null) {
            List<CmsSite> list = getMapper().selectListByQuery(QueryWrapper.create().limit(1));
            if (list != null && !list.isEmpty()) {
                site = list.getFirst();
            }
        }
        if (site == null) {
            site = CmsSite.builder()
                    .id(DEFAULT_SITE_ID)
                    .siteName("FlexBoot4 数字化门户")
                    .siteSubtitle("企业级 Java 25 + Vue 3 模块化全栈内容与静态建站平台")
                    .seoKeywords("FlexBoot4,CMS,静态网站")
                    .seoDescription("基于 FlexBoot4 内容管理底座构建的离线静态门户网站。")
                    .copyright("Copyright © 2026 FlexBoot4 Studio. All rights reserved.")
                    .themeColor("#2563eb")
                    .pageSize(6)
                    .heroTitle("内容驱动 · 一键构建高性能静态网站")
                    .heroSubtitle("在后台管理栏目、文章、标签与附件，一键发布纯离线静态官网。")
                    .heroCtaText("站内检索")
                    .heroCtaUrl("search/index.html")
                    .footerLinksJson(DEFAULT_FOOTER_LINKS)
                    .autoPublishSiteOnApprove(Boolean.TRUE)
                    .status(1)
                    .activeTheme("default")
                    .build();
            super.save(site);
        }
        if (!StringUtils.hasText(site.getActiveTheme())) {
            site.setActiveTheme("default");
        }
        RelationManager.queryRelations(getMapper(), List.of(site));
        return site;
    }

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public CmsSite updateSiteConfig(CmsSiteUpdateReq req) {
        if (req == null) {
            throw new BusinessException(400, "站点配置请求不能为空");
        }
        if (StringUtils.hasText(req.getFooterLinksJson())) {
            try {
                OBJECT_MAPPER.readTree(req.getFooterLinksJson());
            } catch (Exception e) {
                throw new BusinessException(400, "页脚链接 JSON 格式不正确: " + e.getMessage());
            }
        }

        CmsSite existing = getOrCreateDefaultSite();
        boolean clearLogo = req.getLogoFileId() != null && req.getLogoFileId().isBlank();
        boolean clearFavicon = req.getFaviconFileId() != null && req.getFaviconFileId().isBlank();

        existing.setSiteName(req.getSiteName().trim());
        existing.setSiteSubtitle(req.getSiteSubtitle());
        existing.setSiteUrl(req.getSiteUrl());
        if (req.getLogoFileId() != null) {
            existing.setLogoFileId(clearLogo ? null : req.getLogoFileId().trim());
        }
        if (req.getFaviconFileId() != null) {
            existing.setFaviconFileId(clearFavicon ? null : req.getFaviconFileId().trim());
        }
        existing.setSeoKeywords(req.getSeoKeywords());
        existing.setSeoDescription(req.getSeoDescription());
        existing.setCopyright(req.getCopyright());
        existing.setIcpNumber(req.getIcpNumber());
        existing.setThemeColor(StringUtils.hasText(req.getThemeColor()) ? req.getThemeColor().trim() : "#2563eb");
        existing.setPageSize(req.getPageSize() != null ? req.getPageSize() : 6);
        existing.setHeroTitle(req.getHeroTitle());
        existing.setHeroSubtitle(req.getHeroSubtitle());
        existing.setHeroCtaText(req.getHeroCtaText());
        existing.setHeroCtaUrl(req.getHeroCtaUrl());
        existing.setFooterLinksJson(req.getFooterLinksJson());
        if (req.getAutoPublishSiteOnApprove() != null) {
            existing.setAutoPublishSiteOnApprove(req.getAutoPublishSiteOnApprove());
        }
        if (req.getStatus() != null) {
            existing.setStatus(req.getStatus());
        }
        if (req.getActiveTheme() != null) {
            existing.setActiveTheme(normalizeThemeCode(req.getActiveTheme()));
        }
        existing.setRemark(req.getRemark());

        super.updateById(existing, true);

        if (clearLogo || clearFavicon) {
            CmsSiteTableDef siteDef = CmsSiteTableDef.CMS_SITE;
            UpdateChain<CmsSite> chain = UpdateChain.of(new CmsSite(), getMapper());
            if (clearLogo) {
                chain.set(siteDef.LOGO_FILE_ID, null);
            }
            if (clearFavicon) {
                chain.set(siteDef.FAVICON_FILE_ID, null);
            }
            chain.where(siteDef.ID.eq(existing.getId())).update();
            bumpTableVersion(CmsSite.class);
        }

        CmsSite refreshed = getMapper().selectOneById(existing.getId());
        if (refreshed != null) {
            if (!StringUtils.hasText(refreshed.getActiveTheme())) {
                refreshed.setActiveTheme("default");
            }
            RelationManager.queryRelations(getMapper(), List.of(refreshed));
        }
        return refreshed;
    }

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public CmsSite updateActiveTheme(String themeCode) {
        String normalized = normalizeThemeCode(themeCode);
        CmsSite existing = getOrCreateDefaultSite();
        existing.setActiveTheme(normalized);
        super.updateById(existing, true);
        CmsSite refreshed = getMapper().selectOneById(existing.getId());
        if (refreshed != null) {
            RelationManager.queryRelations(getMapper(), List.of(refreshed));
            return refreshed;
        }
        return existing;
    }

    private String normalizeThemeCode(String themeCode) {
        String normalized = StringUtils.hasText(themeCode) ? themeCode.trim() : "default";
        if (!THEME_CODE_PATTERN.matcher(normalized).matches()) {
            throw new BusinessException(400, "非法的主题编码（仅支持字母、数字、下划线或中划线，长度 1~50）: " + themeCode);
        }
        return normalized;
    }

    @Override
    public CmsSiteStatsVO getSiteStats() {
        CmsCategoryTableDef cat = CmsCategoryTableDef.CMS_CATEGORY;
        CmsArticleTableDef art = CmsArticleTableDef.CMS_ARTICLE;
        CmsTagTableDef tag = CmsTagTableDef.CMS_TAG;
        CmsArticleFileTableDef af = CmsArticleFileTableDef.CMS_ARTICLE_FILE;
        CmsTemplatePublishRecordTableDef rec = CmsTemplatePublishRecordTableDef.CMS_TEMPLATE_PUBLISH_RECORD;

        long categoryCount = categoryMapper.selectCountByQuery(
                QueryWrapper.create().where(cat.STATUS.eq(1)).and(cat.DEL_FLAG.eq(0))
        );
        long totalArticles = articleMapper.selectCountByQuery(QueryWrapper.create().where(art.DEL_FLAG.eq(0)));
        long publishedCount = countArticlesByStatus(art, ArticleStatusEnum.PUBLISHED.name());
        long pendingCount = countArticlesByStatus(art, ArticleStatusEnum.PENDING.name());
        long draftCount = countArticlesByStatus(art, ArticleStatusEnum.DRAFT.name());
        long rejectedCount = countArticlesByStatus(art, ArticleStatusEnum.REJECTED.name());
        long offlineCount = countArticlesByStatus(art, ArticleStatusEnum.OFFLINE.name());
        long tagCount = tagMapper.selectCountByQuery(QueryWrapper.create().where(tag.DEL_FLAG.eq(0)));
        long attachmentCount = articleFileMapper.selectCountByQuery(QueryWrapper.create().where(af.DEL_FLAG.eq(0)));

        CmsTemplatePublishRecord latest = publishRecordMapper.selectOneByQuery(
                QueryWrapper.create()
                        .where(rec.DEL_FLAG.eq(0))
                        .orderBy(rec.CREATE_TIME, false)
                        .limit(1)
        );

        return CmsSiteStatsVO.builder()
                .categoryCount(categoryCount)
                .totalArticleCount(totalArticles)
                .publishedArticleCount(publishedCount)
                .pendingArticleCount(pendingCount)
                .draftArticleCount(draftCount)
                .rejectedArticleCount(rejectedCount)
                .offlineArticleCount(offlineCount)
                .tagCount(tagCount)
                .attachmentCount(attachmentCount)
                .latestPublishName(latest != null ? latest.getPublishName() : null)
                .latestPublishStatus(latest != null ? latest.getStatus() : null)
                .latestIndexRelativeUrl(latest != null ? latest.getIndexRelativeUrl() : null)
                .latestZipRelativeUrl(latest != null ? latest.getZipRelativeUrl() : null)
                .latestFileCount(latest != null ? latest.getFileCount() : null)
                .latestPublishTime(latest != null ? latest.getCreateTime() : null)
                .build();
    }

    private long countArticlesByStatus(CmsArticleTableDef art, String status) {
        return articleMapper.selectCountByQuery(
                QueryWrapper.create()
                        .where(art.STATUS.eq(status))
                        .and(art.DEL_FLAG.eq(0))
        );
    }
}
