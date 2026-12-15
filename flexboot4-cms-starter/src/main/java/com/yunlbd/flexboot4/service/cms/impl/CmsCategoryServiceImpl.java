package com.yunlbd.flexboot4.service.cms.impl;

import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.update.UpdateChain;
import com.yunlbd.flexboot4.common.exception.BusinessException;
import com.yunlbd.flexboot4.entity.cms.CmsArticle;
import com.yunlbd.flexboot4.entity.cms.CmsCategory;
import com.yunlbd.flexboot4.entity.cms.table.CmsArticleTableDef;
import com.yunlbd.flexboot4.entity.cms.table.CmsCategoryTableDef;
import com.yunlbd.flexboot4.mapper.CmsArticleMapper;
import com.yunlbd.flexboot4.mapper.CmsCategoryMapper;
import com.yunlbd.flexboot4.service.cms.CmsCategoryService;
import com.yunlbd.flexboot4.service.sys.impl.CacheableBaseServiceImpl;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.Serializable;
import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
@CacheConfig(cacheNames = "cmsCategory")
public class CmsCategoryServiceImpl extends CacheableBaseServiceImpl<CmsCategoryMapper, CmsCategory> implements CmsCategoryService {

    private final CmsArticleMapper articleMapper;

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean save(@NonNull CmsCategory entity) {
        normalizeDefaults(entity);
        validateCategory(entity, null);
        return super.save(entity);
    }

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean updateById(@NonNull CmsCategory entity, boolean ignoreNulls) {
        boolean clearParent = entity.getParentId() != null && entity.getParentId().isBlank();
        boolean clearCover = entity.getCoverFileId() != null && entity.getCoverFileId().isBlank();

        if (clearParent) {
            entity.setParentId(null);
        }
        if (clearCover) {
            entity.setCoverFileId(null);
        }

        if (StringUtils.hasText(entity.getCategoryCode())) {
            entity.setCategoryCode(entity.getCategoryCode().trim());
        }
        validateCategory(entity, entity.getId());

        boolean ok = super.updateById(entity, ignoreNulls);
        if (ok && (clearParent || clearCover) && StringUtils.hasText(entity.getId())) {
            CmsCategoryTableDef cat = CmsCategoryTableDef.CMS_CATEGORY;
            UpdateChain<CmsCategory> chain = UpdateChain.of(new CmsCategory(), getMapper());
            if (clearParent) {
                chain.set(cat.PARENT_ID, null);
            }
            if (clearCover) {
                chain.set(cat.COVER_FILE_ID, null);
            }
            chain.where(cat.ID.eq(entity.getId())).update();
            bumpTableVersion(CmsCategory.class);
        }
        return ok;
    }

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean removeById(@NonNull Serializable id) {
        ensureDeletable(id);
        return super.removeById(id);
    }

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean removeByIds(Collection<? extends Serializable> ids) {
        if (ids != null) {
            for (Serializable id : ids) {
                ensureDeletable(id);
            }
        }
        return super.removeByIds(ids);
    }

    private void normalizeDefaults(CmsCategory entity) {
        if (entity.getParentId() != null && entity.getParentId().isBlank()) {
            entity.setParentId(null);
        }
        if (entity.getCoverFileId() != null && entity.getCoverFileId().isBlank()) {
            entity.setCoverFileId(null);
        }
        if (entity.getCategoryCode() != null) {
            entity.setCategoryCode(entity.getCategoryCode().trim());
        }
        if (entity.getCategoryName() != null) {
            entity.setCategoryName(entity.getCategoryName().trim());
        }
        if (entity.getStatus() == null) {
            entity.setStatus(1);
        }
        if (entity.getSortOrder() == null) {
            entity.setSortOrder(0);
        }
        if (entity.getShowInNav() == null) {
            entity.setShowInNav(Boolean.TRUE);
        }
        if (!StringUtils.hasText(entity.getTemplateName())) {
            entity.setTemplateName("category.html");
        }
    }

    private void validateCategory(CmsCategory entity, String currentId) {
        if (!StringUtils.hasText(entity.getCategoryName())) {
            throw new BusinessException(400, "栏目名称不能为空");
        }
        if (!StringUtils.hasText(entity.getCategoryCode())) {
            throw new BusinessException(400, "栏目编码不能为空");
        }
        String code = entity.getCategoryCode().trim();
        CmsCategoryTableDef cat = CmsCategoryTableDef.CMS_CATEGORY;
        QueryWrapper dupQuery = QueryWrapper.create()
                .where(cat.CATEGORY_CODE.eq(code))
                .and(cat.DEL_FLAG.eq(0));
        if (StringUtils.hasText(currentId)) {
            dupQuery.and(cat.ID.ne(currentId));
        }
        if (getMapper().selectCountByQuery(dupQuery) > 0) {
            throw new BusinessException(400, "栏目编码已存在: " + code);
        }

        if (StringUtils.hasText(entity.getParentId())) {
            String parentId = entity.getParentId().trim();
            if (Objects.equals(parentId, currentId)) {
                throw new BusinessException(400, "父栏目不能设置为自己");
            }
            CmsCategory parent = getMapper().selectOneById(parentId);
            if (parent == null) {
                throw new BusinessException(400, "父栏目不存在: " + parentId);
            }
            if (StringUtils.hasText(currentId)) {
                ensureNoCycle(currentId, parentId);
            }
        }
    }

    private void ensureNoCycle(String currentId, String targetParentId) {
        Set<String> visited = new HashSet<>();
        visited.add(currentId);
        String cursor = targetParentId;
        while (StringUtils.hasText(cursor)) {
            if (!visited.add(cursor)) {
                throw new BusinessException(400, "不能将子孙栏目设为当前栏目的父栏目");
            }
            CmsCategory node = getMapper().selectOneById(cursor);
            cursor = node != null ? node.getParentId() : null;
        }
    }

    private void ensureDeletable(Serializable id) {
        String categoryId = String.valueOf(id);
        CmsCategoryTableDef cat = CmsCategoryTableDef.CMS_CATEGORY;
        long childCount = getMapper().selectCountByQuery(
                QueryWrapper.create()
                        .where(cat.PARENT_ID.eq(categoryId))
                        .and(cat.DEL_FLAG.eq(0))
        );
        if (childCount > 0) {
            throw new BusinessException(400, "该栏目下存在子栏目，请先删除或迁移子栏目");
        }

        CmsArticleTableDef art = CmsArticleTableDef.CMS_ARTICLE;
        long articleCount = articleMapper.selectCountByQuery(
                QueryWrapper.create()
                        .where(art.CATEGORY_ID.eq(categoryId))
                        .and(art.DEL_FLAG.eq(0))
        );
        if (articleCount > 0) {
            throw new BusinessException(400, "该栏目下仍有关联文章，请先调整或删除相关文章");
        }
    }
}
