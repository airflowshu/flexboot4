package com.yunlbd.flexboot4.service.cms.impl;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.relation.RelationManager;
import com.yunlbd.flexboot4.common.exception.BusinessException;
import com.yunlbd.flexboot4.dto.SearchDto;
import com.yunlbd.flexboot4.entity.cms.CmsArticleFile;
import com.yunlbd.flexboot4.entity.cms.table.CmsArticleFileTableDef;
import com.yunlbd.flexboot4.mapper.CmsArticleFileMapper;
import com.yunlbd.flexboot4.query.DefaultQueryWrapperBuilder;
import com.yunlbd.flexboot4.query.SearchDtoUtils;
import com.yunlbd.flexboot4.service.cms.CmsArticleFileService;
import com.yunlbd.flexboot4.service.sys.impl.CacheableBaseServiceImpl;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
@CacheConfig(cacheNames = "cmsArticleFile")
public class CmsArticleFileServiceImpl extends CacheableBaseServiceImpl<CmsArticleFileMapper, CmsArticleFile> implements CmsArticleFileService {

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean save(@NonNull CmsArticleFile entity) {
        if (!StringUtils.hasText(entity.getArticleId()) || !StringUtils.hasText(entity.getFileId())) {
            throw new BusinessException(400, "文章ID与文件ID不能为空");
        }
        CmsArticleFileTableDef af = CmsArticleFileTableDef.CMS_ARTICLE_FILE;
        long dup = getMapper().selectCountByQuery(
                QueryWrapper.create()
                        .where(af.ARTICLE_ID.eq(entity.getArticleId().trim()))
                        .and(af.FILE_ID.eq(entity.getFileId().trim()))
                        .and(af.DEL_FLAG.eq(0))
        );
        if (dup > 0) {
            throw new BusinessException(400, "该文件已关联至当前文章，请勿重复关联");
        }
        if (entity.getSortOrder() == null) {
            entity.setSortOrder(0);
        }
        return super.save(entity);
    }

    @Override
    public Page<CmsArticleFile> pageWithRelations(SearchDto searchDto) {
        SearchDto normalized = searchDto == null ? new SearchDto() : searchDto;
        Page<CmsArticleFile> page = new Page<>(normalized.getPageNumber(), normalized.getPageSize());
        QueryWrapper queryWrapper = DefaultQueryWrapperBuilder.get().build(normalized, CmsArticleFile.class);
        Page<CmsArticleFile> result = cacheProxy().page(page, queryWrapper);
        RelationManager.queryRelations(getMapper(), result.getRecords());
        if (SearchDtoUtils.hasQualifiedPaths(normalized)) {
            SearchDtoUtils.filterRelationCollections(normalized, CmsArticleFile.class, result.getRecords());
        }
        return result;
    }

    @Override
    public List<CmsArticleFile> listWithRelations(SearchDto searchDto, int maxSize) {
        SearchDto normalized = searchDto == null ? new SearchDto() : searchDto;
        QueryWrapper queryWrapper = DefaultQueryWrapperBuilder.get().build(normalized, CmsArticleFile.class);
        if (maxSize > 0) {
            queryWrapper.limit(maxSize);
        }
        List<CmsArticleFile> result = cacheProxy().list(queryWrapper);
        RelationManager.queryRelations(getMapper(), result);
        if (SearchDtoUtils.hasQualifiedPaths(normalized)) {
            SearchDtoUtils.filterRelationCollections(normalized, CmsArticleFile.class, result);
        }
        return result;
    }
}
