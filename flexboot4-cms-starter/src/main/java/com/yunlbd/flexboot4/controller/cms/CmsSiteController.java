package com.yunlbd.flexboot4.controller.cms;

import com.yunlbd.flexboot4.common.ApiResult;
import com.yunlbd.flexboot4.common.annotation.OperLog;
import com.yunlbd.flexboot4.common.annotation.RequirePermission;
import com.yunlbd.flexboot4.common.enums.BusinessType;
import com.yunlbd.flexboot4.config.ApiTagGroup;
import com.yunlbd.flexboot4.converter.DefaultCrudMapper;
import com.yunlbd.flexboot4.dto.cms.CmsSiteUpdateReq;
import com.yunlbd.flexboot4.entity.cms.CmsSite;
import com.yunlbd.flexboot4.service.cms.CmsSitePublishService;
import com.yunlbd.flexboot4.service.cms.CmsSiteService;
import com.yunlbd.flexboot4.service.cms.CmsTemplateService;
import com.yunlbd.flexboot4.vo.cms.CmsSiteStatsVO;
import com.yunlbd.flexboot4.vo.cms.CmsSiteVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/cms/site")
@Tag(name = "站点设置与发布", description = "CmsSite - CMS站点配置、统计与全站静态发布")
@ApiTagGroup(group = "内容管理")
@RequiredArgsConstructor
public class CmsSiteController {

    private final CmsSiteService cmsSiteService;
    private final CmsSitePublishService cmsSitePublishService;
    private final DefaultCrudMapper<CmsSite, CmsSiteUpdateReq, CmsSiteUpdateReq, CmsSiteVO, CmsSiteVO> mapper =
            new DefaultCrudMapper<>(CmsSite.class, CmsSiteVO.class, CmsSiteVO.class);

    @GetMapping
    @Operation(summary = "获取站点配置", description = "读取当前默认站点配置（缺失时自动初始化）")
    @OperLog(title = "获取站点配置", businessType = BusinessType.QUERY, isSaveResponseData = false)
    @RequirePermission("cms:site:view")
    public ApiResult<CmsSiteVO> getSite() {
        return ApiResult.success(mapper.toDetailVO(cmsSiteService.getOrCreateDefaultSite()));
    }

    @PutMapping
    @Operation(summary = "保存站点配置", description = "更新站点名称、主题色、Hero、SEO 与页脚配置")
    @OperLog(title = "保存站点配置", businessType = BusinessType.UPDATE)
    @RequirePermission("cms:site:edit")
    public ApiResult<CmsSiteVO> updateSite(@Valid @RequestBody CmsSiteUpdateReq request) {
        return ApiResult.success(mapper.toDetailVO(cmsSiteService.updateSiteConfig(request)));
    }

    @GetMapping("/stats")
    @Operation(summary = "获取站点内容统计", description = "汇总栏目、各状态文章、标签、附件与最近发布记录")
    @OperLog(title = "获取站点统计", businessType = BusinessType.QUERY, isSaveResponseData = false)
    @RequirePermission("cms:site:view")
    public ApiResult<CmsSiteStatsVO> getStats() {
        return ApiResult.success(cmsSiteService.getSiteStats());
    }

    @PostMapping("/publish")
    @Operation(summary = "一键发布静态站点", description = "将后台站点设置、栏目、已发布文章、标签及附件渲染生成完整静态网站并打 ZIP 包")
    @OperLog(title = "发布静态站点", businessType = BusinessType.OTHER, isSaveResponseData = false)
    @RequirePermission("cms:site:publish")
    public ApiResult<CmsTemplateService.PublishResult> publishSite() {
        return ApiResult.success(cmsSitePublishService.publishSite());
    }
}
