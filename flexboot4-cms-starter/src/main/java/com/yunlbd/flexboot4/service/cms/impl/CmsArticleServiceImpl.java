package com.yunlbd.flexboot4.service.cms.impl;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.relation.RelationManager;
import com.mybatisflex.core.update.UpdateChain;
import com.yunlbd.flexboot4.auth.CurrentUserProvider;
import com.yunlbd.flexboot4.common.annotation.BumpTableVersion;
import com.yunlbd.flexboot4.common.exception.BusinessException;
import com.yunlbd.flexboot4.config.CmsRenderProperties;
import com.yunlbd.flexboot4.dto.SearchDto;
import com.yunlbd.flexboot4.entity.cms.ArticleStatusEnum;
import com.yunlbd.flexboot4.entity.cms.CmsArticle;
import com.yunlbd.flexboot4.entity.cms.CmsArticleTag;
import com.yunlbd.flexboot4.entity.cms.CmsSite;
import com.yunlbd.flexboot4.entity.cms.table.CmsArticleTableDef;
import com.yunlbd.flexboot4.entity.cms.table.CmsArticleTagTableDef;
import com.yunlbd.flexboot4.mapper.CmsArticleMapper;
import com.yunlbd.flexboot4.mapper.CmsArticleTagMapper;
import com.yunlbd.flexboot4.query.DefaultQueryWrapperBuilder;
import com.yunlbd.flexboot4.query.SearchDtoUtils;
import com.yunlbd.flexboot4.service.cms.CmsArticleService;
import com.yunlbd.flexboot4.service.cms.CmsContentSanitizer;
import com.yunlbd.flexboot4.service.cms.CmsSitePublishService;
import com.yunlbd.flexboot4.service.cms.CmsSiteService;
import com.yunlbd.flexboot4.service.cms.CmsTagService;
import com.yunlbd.flexboot4.service.cms.CmsTemplateRenderService;
import com.yunlbd.flexboot4.service.sys.impl.CacheableBaseServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Slf4j
@Service
@CacheConfig(cacheNames = "cmsArticle")
public class CmsArticleServiceImpl extends CacheableBaseServiceImpl<CmsArticleMapper, CmsArticle> implements CmsArticleService {

    private final CmsTemplateRenderService templateRenderService;
    private final CmsContentSanitizer cmsContentSanitizer;
    private final CmsRenderProperties cmsRenderProperties;
    private final CurrentUserProvider currentUserProvider;
    private final CmsArticleTagMapper articleTagMapper;
    private final CmsTagService cmsTagService;
    private final CmsSiteService cmsSiteService;
    private final ObjectProvider<CmsSitePublishService> sitePublishServiceProvider;

    public CmsArticleServiceImpl(CmsTemplateRenderService templateRenderService,
                                 CmsContentSanitizer cmsContentSanitizer,
                                 CmsRenderProperties cmsRenderProperties,
                                 CurrentUserProvider currentUserProvider,
                                 CmsArticleTagMapper articleTagMapper,
                                 CmsTagService cmsTagService,
                                 CmsSiteService cmsSiteService,
                                 ObjectProvider<CmsSitePublishService> sitePublishServiceProvider) {
        this.templateRenderService = templateRenderService;
        this.cmsContentSanitizer = cmsContentSanitizer;
        this.cmsRenderProperties = cmsRenderProperties;
        this.currentUserProvider = currentUserProvider;
        this.articleTagMapper = articleTagMapper;
        this.cmsTagService = cmsTagService;
        this.cmsSiteService = cmsSiteService;
        this.sitePublishServiceProvider = sitePublishServiceProvider;
    }

    @Override
    public Page<CmsArticle> pageWithPermissionFilter(SearchDto searchDto) {
        SearchDto normalized = searchDto == null ? new SearchDto() : searchDto;
        String currentUserId = currentUserProvider.getUserId();
        List<String> permissionCodes = currentUserProvider.getPermissionCodes();
        boolean isAdmin = "1".equals(currentUserId)
                || (permissionCodes != null && (permissionCodes.contains("cms:article:review")
                || permissionCodes.contains("cms:article:publish")));

        Page<CmsArticle> page = new Page<>(normalized.getPageNumber(), normalized.getPageSize());
        QueryWrapper queryWrapper = DefaultQueryWrapperBuilder.get().build(normalized, CmsArticle.class);

        if (!isAdmin) {
            String requiredUserId = Objects.requireNonNull(currentUserId, "current userId is required");
            queryWrapper.and(CmsArticle::getCreateBy).eq(requiredUserId);
        }

        Page<CmsArticle> result = cacheProxy().page(page, queryWrapper);
        if (result.getRecords() != null && !result.getRecords().isEmpty()) {
            RelationManager.queryRelations(getMapper(), result.getRecords());
        }
        if (SearchDtoUtils.hasQualifiedPaths(normalized)) {
            SearchDtoUtils.filterRelationCollections(normalized, CmsArticle.class, result.getRecords());
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean submitForReview(String articleId) {
        CmsArticle article = getMapper().selectOneById(articleId);
        if (article == null) {
            throw new BusinessException(404, "文章不存在");
        }
        String status = article.getStatus();
        if (!ArticleStatusEnum.DRAFT.name().equals(status)
                && !ArticleStatusEnum.REJECTED.name().equals(status)
                && !ArticleStatusEnum.OFFLINE.name().equals(status)) {
            throw new BusinessException(400, "只有草稿、被驳回或已下线的文章可以提交审核");
        }

        CmsArticle update = CmsArticle.builder()
                .id(articleId)
                .status(ArticleStatusEnum.PENDING.name())
                .build();
        return super.updateById(update, true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean approveArticle(String articleId, String reviewComment) {
        CmsArticle article = getMapper().selectOneById(articleId);
        if (article == null) {
            throw new BusinessException(404, "文章不存在");
        }
        if (!ArticleStatusEnum.PENDING.name().equals(article.getStatus())) {
            throw new BusinessException(400, "只有待审核的文章可以审核通过");
        }

        String reviewerId = currentUserProvider.getUserId();
        LocalDateTime now = LocalDateTime.now();

        CmsArticle update = CmsArticle.builder()
                .id(articleId)
                .status(ArticleStatusEnum.PUBLISHED.name())
                .reviewerId(reviewerId)
                .reviewTime(now)
                .reviewComment(reviewComment)
                .publishTime(article.getPublishTime() != null ? article.getPublishTime() : now)
                .build();
        boolean updated = super.updateById(update, true);
        if (updated) {
            handleAfterPublishStatusChange(articleId, true);
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean rejectArticle(String articleId, String reviewComment) {
        CmsArticle article = getMapper().selectOneById(articleId);
        if (article == null) {
            throw new BusinessException(404, "文章不存在");
        }
        if (!ArticleStatusEnum.PENDING.name().equals(article.getStatus())) {
            throw new BusinessException(400, "只有待审核的文章可以驳回");
        }

        String reviewerId = currentUserProvider.getUserId();
        LocalDateTime now = LocalDateTime.now();

        CmsArticle update = CmsArticle.builder()
                .id(articleId)
                .status(ArticleStatusEnum.REJECTED.name())
                .reviewerId(reviewerId)
                .reviewTime(now)
                .reviewComment(reviewComment)
                .build();
        return super.updateById(update, true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean publishArticle(String articleId) {
        CmsArticle article = getMapper().selectOneById(articleId);
        if (article == null) {
            throw new BusinessException(404, "文章不存在");
        }
        String reviewerId = currentUserProvider.getUserId();
        LocalDateTime now = LocalDateTime.now();

        CmsArticle update = CmsArticle.builder()
                .id(articleId)
                .status(ArticleStatusEnum.PUBLISHED.name())
                .reviewerId(reviewerId)
                .reviewTime(now)
                .publishTime(article.getPublishTime() != null ? article.getPublishTime() : now)
                .build();
        boolean updated = super.updateById(update, true);
        if (updated) {
            handleAfterPublishStatusChange(articleId, true);
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean offlineArticle(String articleId) {
        CmsArticle article = getMapper().selectOneById(articleId);
        if (article == null) {
            throw new BusinessException(404, "文章不存在");
        }
        if (!ArticleStatusEnum.PUBLISHED.name().equals(article.getStatus())) {
            throw new BusinessException(400, "只有已发布的文章可以下线");
        }
        CmsArticle update = CmsArticle.builder()
                .id(articleId)
                .status(ArticleStatusEnum.OFFLINE.name())
                .build();
        boolean updated = super.updateById(update, true);
        if (updated) {
            CmsArticleTableDef art = CmsArticleTableDef.CMS_ARTICLE;
            UpdateChain.of(new CmsArticle(), getMapper())
                    .set(art.STATIC_URL, null)
                    .where(art.ID.eq(articleId))
                    .update();
            handleAfterPublishStatusChange(articleId, false);
        }
        return updated;
    }

    @Override
    @BumpTableVersion(CmsArticle.class)
    public boolean incrementViewCount(String articleId) {
        CmsArticleTableDef article = CmsArticleTableDef.CMS_ARTICLE;
        return UpdateChain.of(new CmsArticle(), getMapper())
                .setRaw(article.VIEW_COUNT, "coalesce(view_count, 0) + 1", true)
                .where(article.ID.eq(articleId))
                .and(article.DEL_FLAG.eq(0))
                .update();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean save(@NonNull CmsArticle entity) {
        normalizeArticleFields(entity, true);
        validateUniqueSlug(entity.getSlug(), null);
        cmsContentSanitizer.sanitizeForPersistence(entity);
        boolean saved = super.save(entity);
        if (saved && (Boolean.TRUE.equals(entity.getSyncTags()) || (entity.getTagIds() != null && !entity.getTagIds().isEmpty()))) {
            syncArticleTags(entity.getId(), entity.getTagIds());
        }
        return saved;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean updateById(@NonNull CmsArticle entity, boolean ignoreNulls) {
        boolean clearCover = entity.getCoverFileId() != null && entity.getCoverFileId().isBlank();
        boolean clearSlug = entity.getSlug() != null && entity.getSlug().isBlank();
        normalizeArticleFields(entity, false);
        if (StringUtils.hasText(entity.getSlug())) {
            validateUniqueSlug(entity.getSlug(), entity.getId());
        }
        cmsContentSanitizer.sanitizeForPersistence(entity);

        boolean updated = super.updateById(entity, ignoreNulls);
        if (updated && (clearCover || clearSlug) && StringUtils.hasText(entity.getId())) {
            CmsArticleTableDef art = CmsArticleTableDef.CMS_ARTICLE;
            UpdateChain<CmsArticle> chain = UpdateChain.of(new CmsArticle(), getMapper());
            if (clearCover) {
                chain.set(art.COVER_FILE_ID, null);
            }
            if (clearSlug) {
                chain.set(art.SLUG, null);
            }
            chain.where(art.ID.eq(entity.getId())).update();
            bumpTableVersion(CmsArticle.class);
        }
        if (updated && Boolean.TRUE.equals(entity.getSyncTags()) && StringUtils.hasText(entity.getId())) {
            syncArticleTags(entity.getId(), entity.getTagIds());
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean removeById(@NonNull Serializable id) {
        String articleId = String.valueOf(id);
        Set<String> affectedTags = cleanupArticleTags(List.of(articleId));
        boolean removed = super.removeById(id);
        if (removed && !affectedTags.isEmpty()) {
            cmsTagService.recalculateUseCounts(affectedTags);
        }
        return removed;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean removeByIds(Collection<? extends Serializable> ids) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        List<String> articleIds = ids.stream().map(String::valueOf).toList();
        Set<String> affectedTags = cleanupArticleTags(articleIds);
        boolean removed = super.removeByIds(ids);
        if (removed && !affectedTags.isEmpty()) {
            cmsTagService.recalculateUseCounts(affectedTags);
        }
        return removed;
    }

    @Override
    public String renderPreviewPage(String articleId) {
        CmsArticle article = getMapper().selectOneById(articleId);
        if (article == null) {
            throw new BusinessException(404, "文章不存在");
        }
        RelationManager.queryRelations(getMapper(), List.of(article));
        CmsSitePublishService publishService = sitePublishServiceProvider != null
                ? sitePublishServiceProvider.getIfAvailable()
                : null;
        if (publishService != null) {
            return publishService.renderArticlePreview(article);
        }
        return templateRenderService.renderArticle(article).relativeUrl();
    }

    @Override
    public String renderPublishedPage(String articleId) {
        CmsArticle article = getMapper().selectOneById(articleId);
        if (article == null) {
            throw new BusinessException(404, "文章不存在");
        }
        if (!ArticleStatusEnum.PUBLISHED.name().equals(article.getStatus())) {
            throw new BusinessException(400, "只有已发布文章可以生成发布页");
        }
        RelationManager.queryRelations(getMapper(), List.of(article));
        return templateRenderService.renderArticle(article).relativeUrl();
    }

    private void handleAfterPublishStatusChange(String articleId, boolean published) {
        CmsSite site = cmsSiteService.getOrCreateDefaultSite();
        CmsSitePublishService publishService = sitePublishServiceProvider != null
                ? sitePublishServiceProvider.getIfAvailable()
                : null;
        if (Boolean.TRUE.equals(site.getAutoPublishSiteOnApprove()) && publishService != null) {
            try {
                publishService.publishSite();
                return;
            } catch (Exception e) {
                log.warn("自动重建静态站点失败（articleId={}）: {}", articleId, e.getMessage());
            }
        }
        if (published && cmsRenderProperties.isAutoGenerateOnApprove()) {
            renderPublishedPage(articleId);
        }
    }

    private void normalizeArticleFields(CmsArticle entity, boolean isCreate) {
        if (entity.getCoverFileId() != null && entity.getCoverFileId().isBlank()) {
            entity.setCoverFileId(null);
        }
        if (entity.getSlug() != null) {
            String trimmed = entity.getSlug().trim();
            entity.setSlug(trimmed.isEmpty() ? null : trimmed);
        }
        if (isCreate) {
            if (!StringUtils.hasText(entity.getStatus())) {
                entity.setStatus(ArticleStatusEnum.DRAFT.name());
            }
            if (entity.getViewCount() == null) {
                entity.setViewCount(0);
            }
            if (entity.getLikeCount() == null) {
                entity.setLikeCount(0);
            }
            if (entity.getSortOrder() == null) {
                entity.setSortOrder(0);
            }
            if (entity.getIsTop() == null) {
                entity.setIsTop(Boolean.FALSE);
            }
            if (entity.getIsRecommend() == null) {
                entity.setIsRecommend(Boolean.FALSE);
            }
        }
    }

    private void validateUniqueSlug(String slug, String currentId) {
        if (!StringUtils.hasText(slug)) {
            return;
        }
        CmsArticleTableDef art = CmsArticleTableDef.CMS_ARTICLE;
        QueryWrapper query = QueryWrapper.create()
                .where(art.SLUG.eq(slug))
                .and(art.DEL_FLAG.eq(0));
        if (StringUtils.hasText(currentId)) {
            query.and(art.ID.ne(currentId));
        }
        if (getMapper().selectCountByQuery(query) > 0) {
            throw new BusinessException(400, "文章路径别名已存在: " + slug);
        }
    }

    private void syncArticleTags(String articleId, List<String> tagIds) {
        CmsArticleTagTableDef at = CmsArticleTagTableDef.CMS_ARTICLE_TAG;
        List<CmsArticleTag> existing = articleTagMapper.selectListByQuery(
                QueryWrapper.create()
                        .where(at.ARTICLE_ID.eq(articleId))
                        .and(at.DEL_FLAG.eq(0))
        );

        Set<String> targetIds = new LinkedHashSet<>();
        if (tagIds != null) {
            for (String tagId : tagIds) {
                if (StringUtils.hasText(tagId)) {
                    targetIds.add(tagId.trim());
                }
            }
        }

        Set<String> existingTagIds = new LinkedHashSet<>();
        Set<String> affectedTagIds = new LinkedHashSet<>(targetIds);
        for (CmsArticleTag rel : existing) {
            existingTagIds.add(rel.getTagId());
            affectedTagIds.add(rel.getTagId());
            if (!targetIds.contains(rel.getTagId())) {
                articleTagMapper.deleteById(rel.getId());
            }
        }

        for (String tagId : targetIds) {
            if (!existingTagIds.contains(tagId)) {
                CmsArticleTag binding = CmsArticleTag.builder()
                        .articleId(articleId)
                        .tagId(tagId)
                        .build();
                articleTagMapper.insert(binding);
            }
        }

        if (!affectedTagIds.isEmpty()) {
            cmsTagService.recalculateUseCounts(affectedTagIds);
        }
    }

    private Set<String> cleanupArticleTags(List<String> articleIds) {
        if (articleIds == null || articleIds.isEmpty()) {
            return Set.of();
        }
        CmsArticleTagTableDef at = CmsArticleTagTableDef.CMS_ARTICLE_TAG;
        List<CmsArticleTag> relations = articleTagMapper.selectListByQuery(
                QueryWrapper.create()
                        .where(at.ARTICLE_ID.in(articleIds))
                        .and(at.DEL_FLAG.eq(0))
        );
        if (relations == null || relations.isEmpty()) {
            return Set.of();
        }
        Set<String> affectedTagIds = new LinkedHashSet<>();
        for (CmsArticleTag rel : relations) {
            affectedTagIds.add(rel.getTagId());
            articleTagMapper.deleteById(rel.getId());
        }
        return affectedTagIds;
    }
}
