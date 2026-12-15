package com.yunlbd.flexboot4.service.cms.impl;

import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.update.UpdateChain;
import com.yunlbd.flexboot4.common.exception.BusinessException;
import com.yunlbd.flexboot4.entity.cms.CmsArticleTag;
import com.yunlbd.flexboot4.entity.cms.CmsTag;
import com.yunlbd.flexboot4.entity.cms.table.CmsArticleTableDef;
import com.yunlbd.flexboot4.entity.cms.table.CmsArticleTagTableDef;
import com.yunlbd.flexboot4.entity.cms.table.CmsTagTableDef;
import com.yunlbd.flexboot4.mapper.CmsArticleTagMapper;
import com.yunlbd.flexboot4.mapper.CmsTagMapper;
import com.yunlbd.flexboot4.service.cms.CmsTagService;
import com.yunlbd.flexboot4.service.sys.impl.CacheableBaseServiceImpl;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@CacheConfig(cacheNames = "cmsTag")
public class CmsTagServiceImpl extends CacheableBaseServiceImpl<CmsTagMapper, CmsTag> implements CmsTagService {

    private final CmsArticleTagMapper articleTagMapper;

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean save(@NonNull CmsTag entity) {
        normalizeTag(entity);
        validateUniqueTagName(entity.getTagName(), null);
        if (entity.getUseCount() == null) {
            entity.setUseCount(0);
        }
        return super.save(entity);
    }

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean updateById(@NonNull CmsTag entity, boolean ignoreNulls) {
        normalizeTag(entity);
        if (StringUtils.hasText(entity.getTagName())) {
            validateUniqueTagName(entity.getTagName(), entity.getId());
        }
        return super.updateById(entity, ignoreNulls);
    }

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public void recalculateUseCount(String tagId) {
        if (!StringUtils.hasText(tagId)) {
            return;
        }
        recalculateUseCounts(List.of(tagId));
    }

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public void recalculateUseCounts(Collection<String> tagIds) {
        if (tagIds == null || tagIds.isEmpty()) {
            return;
        }
        Set<String> uniqueIds = new LinkedHashSet<>();
        for (String id : tagIds) {
            if (StringUtils.hasText(id)) {
                uniqueIds.add(id.trim());
            }
        }
        if (uniqueIds.isEmpty()) {
            return;
        }

        CmsArticleTagTableDef at = CmsArticleTagTableDef.CMS_ARTICLE_TAG;
        CmsArticleTableDef art = CmsArticleTableDef.CMS_ARTICLE;
        CmsTagTableDef tagDef = CmsTagTableDef.CMS_TAG;

        for (String tagId : uniqueIds) {
            long count = articleTagMapper.selectCountByQuery(
                    QueryWrapper.create()
                            .from(CmsArticleTag.class)
                            .innerJoin(CmsArticleTableDef.CMS_ARTICLE)
                            .on(at.ARTICLE_ID.eq(art.ID).and(art.DEL_FLAG.eq(0)))
                            .where(at.TAG_ID.eq(tagId))
                            .and(at.DEL_FLAG.eq(0))
            );
            UpdateChain.of(new CmsTag(), getMapper())
                    .set(tagDef.USE_COUNT, (int) count)
                    .where(tagDef.ID.eq(tagId))
                    .and(tagDef.DEL_FLAG.eq(0))
                    .update();
        }
        bumpTableVersion(CmsTag.class);
    }

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public void recalculateAllUseCounts() {
        List<CmsTag> tags = getMapper().selectAll();
        if (tags == null || tags.isEmpty()) {
            return;
        }
        recalculateUseCounts(tags.stream().map(CmsTag::getId).toList());
    }

    private void normalizeTag(CmsTag entity) {
        if (entity.getTagName() != null) {
            entity.setTagName(entity.getTagName().trim());
        }
        if (entity.getTagColor() != null) {
            entity.setTagColor(entity.getTagColor().trim());
        }
    }

    private void validateUniqueTagName(String tagName, String currentId) {
        if (!StringUtils.hasText(tagName)) {
            throw new BusinessException(400, "标签名称不能为空");
        }
        CmsTagTableDef tagDef = CmsTagTableDef.CMS_TAG;
        QueryWrapper query = QueryWrapper.create()
                .where(tagDef.TAG_NAME.eq(tagName))
                .and(tagDef.DEL_FLAG.eq(0));
        if (StringUtils.hasText(currentId)) {
            query.and(tagDef.ID.ne(currentId));
        }
        if (getMapper().selectCountByQuery(query) > 0) {
            throw new BusinessException(400, "标签名称已存在: " + tagName);
        }
    }
}
