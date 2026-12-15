package com.yunlbd.flexboot4.controller.cms;

import com.mybatisflex.core.query.QueryWrapper;
import com.yunlbd.flexboot4.common.ApiResult;
import com.yunlbd.flexboot4.common.annotation.OperLog;
import com.yunlbd.flexboot4.common.annotation.RequirePermission;
import com.yunlbd.flexboot4.common.enums.BusinessType;
import com.yunlbd.flexboot4.common.exception.BusinessException;
import com.yunlbd.flexboot4.config.ApiTagGroup;
import com.yunlbd.flexboot4.dto.SearchDto;
import com.yunlbd.flexboot4.dto.cms.CmsArticleTagBindReq;
import com.yunlbd.flexboot4.entity.cms.CmsArticleTag;
import com.yunlbd.flexboot4.entity.cms.table.CmsArticleTagTableDef;
import com.yunlbd.flexboot4.service.cms.CmsArticleTagService;
import com.yunlbd.flexboot4.service.cms.CmsTagService;
import com.yunlbd.flexboot4.vo.cms.CmsArticleTagVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/cms/article-tag")
@Tag(name = "文章标签关联", description = "CmsArticleTag - CMS文章标签关联管理")
@ApiTagGroup(group = "内容管理")
@RequiredArgsConstructor
public class CmsArticleTagController {

    private final CmsArticleTagService service;
    private final CmsTagService tagService;

    @Operation(summary = "查询文章标签关联")
    @RequirePermission("cms:article:list")
    @PostMapping("/list")
    public ApiResult<List<CmsArticleTagVO>> list(@RequestBody(required = false) SearchDto searchDto) {
        QueryWrapper queryWrapper = com.yunlbd.flexboot4.query.DefaultQueryWrapperBuilder.get()
                .build(searchDto == null ? new SearchDto() : searchDto, CmsArticleTag.class);
        return ApiResult.success(service.list(queryWrapper).stream().map(this::toVO).toList());
    }

    @Operation(summary = "绑定文章标签")
    @OperLog(title = "绑定文章标签", businessType = BusinessType.INSERT)
    @RequirePermission("cms:article:edit")
    @PostMapping
    public ApiResult<Boolean> bind(@Valid @RequestBody CmsArticleTagBindReq request) {
        CmsArticleTagTableDef at = CmsArticleTagTableDef.CMS_ARTICLE_TAG;
        long dup = service.count(
                QueryWrapper.create()
                        .where(at.ARTICLE_ID.eq(request.getArticleId()))
                        .and(at.TAG_ID.eq(request.getTagId()))
                        .and(at.DEL_FLAG.eq(0))
        );
        if (dup > 0) {
            throw new BusinessException(400, "该文章已绑定此标签");
        }
        CmsArticleTag entity = new CmsArticleTag();
        entity.setArticleId(request.getArticleId());
        entity.setTagId(request.getTagId());
        entity.setRemark(request.getRemark());
        boolean saved = service.save(entity);
        if (saved) {
            tagService.recalculateUseCount(request.getTagId());
        }
        return ApiResult.success(saved);
    }

    @Operation(summary = "解绑文章标签")
    @OperLog(title = "解绑文章标签", businessType = BusinessType.DELETE)
    @RequirePermission("cms:article:edit")
    @DeleteMapping("/{id}")
    public ApiResult<Boolean> unbind(@PathVariable String id) {
        CmsArticleTag existing = service.getById(id);
        boolean removed = service.removeById(id);
        if (removed && existing != null) {
            tagService.recalculateUseCount(existing.getTagId());
        }
        return ApiResult.success(removed);
    }

    private CmsArticleTagVO toVO(CmsArticleTag entity) {
        CmsArticleTagVO vo = new CmsArticleTagVO();
        vo.setId(entity.getId());
        vo.setVersion(entity.getVersion());
        vo.setRemark(entity.getRemark());
        vo.setCreateTime(entity.getCreateTime());
        vo.setLastModifyTime(entity.getLastModifyTime());
        vo.setCreateBy(entity.getCreateBy());
        vo.setLastModifyBy(entity.getLastModifyBy());
        vo.setArticleId(entity.getArticleId());
        vo.setTagId(entity.getTagId());
        return vo;
    }
}
