package com.yunlbd.flexboot4.controller.cms;

import com.mybatisflex.core.paginate.Page;
import com.yunlbd.flexboot4.common.ApiResult;
import com.yunlbd.flexboot4.common.annotation.OperLog;
import com.yunlbd.flexboot4.common.annotation.RequirePermission;
import com.yunlbd.flexboot4.common.enums.BusinessType;
import com.yunlbd.flexboot4.config.ApiTagGroup;
import com.yunlbd.flexboot4.entity.cms.CmsTemplatePublishRecord;
import com.yunlbd.flexboot4.service.cms.CmsTemplateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/cms/template")
@Tag(name = "模板管理", description = "TemplateController - CMS 多主题与模板管理")
@ApiTagGroup(group = "内容管理")
@RequiredArgsConstructor
public class TemplateController {

    private final CmsTemplateService cmsTemplateService;

    @GetMapping("/themes")
    @Operation(summary = "查询可用站点主题列表", description = "返回内置主题与自定义主题清单，包含当前启用状态与视觉配置摘要")
    @OperLog(title = "查询站点主题列表", businessType = BusinessType.QUERY, isSaveResponseData = false)
    @RequirePermission("cms:template:view")
    public ApiResult<List<CmsTemplateService.ThemeSummary>> themes() {
        return ApiResult.success(cmsTemplateService.listThemes());
    }

    @PostMapping("/themes")
    @Operation(summary = "基于现有主题克隆新建主题", description = "复制已有主题模板目录创建自定义站点主题")
    @OperLog(title = "新建站点主题", businessType = BusinessType.INSERT)
    @RequirePermission("cms:template:create")
    public ApiResult<CmsTemplateService.ThemeSummary> createTheme(@Valid @RequestBody ThemeCreateRequest request) {
        return ApiResult.success(cmsTemplateService.createTheme(
                request.code(),
                request.name(),
                request.description(),
                request.sourceTheme()
        ));
    }

    @PostMapping("/themes/{themeCode}/activate")
    @Operation(summary = "切换并启用站点主题", description = "更新站点默认启用主题，并可选立即重新构建静态网站")
    @OperLog(title = "启用站点主题", businessType = BusinessType.UPDATE, isSaveResponseData = false)
    @RequirePermission("cms:template:edit")
    public ApiResult<CmsTemplateService.PublishResult> activateTheme(
            @PathVariable("themeCode") String themeCode,
            @RequestParam(value = "republish", defaultValue = "true") boolean republish) {
        return ApiResult.success(cmsTemplateService.activateTheme(themeCode, republish));
    }

    @DeleteMapping("/themes/{themeCode}")
    @Operation(summary = "删除自定义主题", description = "删除未启用的自定义主题目录（内置主题不可删除）")
    @OperLog(title = "删除站点主题", businessType = BusinessType.DELETE)
    @RequirePermission("cms:template:edit")
    public ApiResult<Boolean> deleteTheme(@PathVariable("themeCode") String themeCode) {
        return ApiResult.success(cmsTemplateService.deleteTheme(themeCode));
    }

    @GetMapping("/tree")
    @Operation(summary = "读取模板树", description = "递归读取指定主题（默认当前启用主题）下的 HTML/CSS/JS/SVG/JSON 文件树")
    @OperLog(title = "读取模板树", businessType = BusinessType.QUERY, isSaveResponseData = false)
    @RequirePermission("cms:template:view")
    public ApiResult<List<CmsTemplateService.TemplateTreeNode>> tree(
            @RequestParam(value = "theme", required = false) String theme) {
        return ApiResult.success(cmsTemplateService.getTemplateTree(theme));
    }

    @GetMapping("/file")
    @Operation(summary = "读取模板文件", description = "返回模板源码和预览用 HTML")
    @OperLog(title = "读取模板文件", businessType = BusinessType.QUERY, isSaveResponseData = false)
    @RequirePermission("cms:template:view")
    public ApiResult<CmsTemplateService.TemplateFileDetail> file(
            @RequestParam("path") String path,
            @RequestParam(value = "theme", required = false) String theme) {
        return ApiResult.success(cmsTemplateService.getTemplateFile(theme, path));
    }

    @PutMapping("/file")
    @Operation(summary = "保存模板文件", description = "直接回写模板文件")
    @OperLog(title = "保存模板文件", businessType = BusinessType.UPDATE, isSaveResponseData = false)
    @RequirePermission("cms:template:edit")
    public ApiResult<Boolean> save(@Valid @RequestBody TemplateSaveRequest request) {
        return ApiResult.success(cmsTemplateService.saveTemplateFile(request.theme(), request.path(), request.content()));
    }

    @PostMapping("/file")
    @Operation(summary = "新建模板文件", description = "在模板工作区新建 HTML/CSS/JS/SVG/JSON 文件")
    @OperLog(title = "新建模板文件", businessType = BusinessType.INSERT, isSaveResponseData = false)
    @RequirePermission("cms:template:create")
    public ApiResult<Boolean> create(@Valid @RequestBody TemplateSaveRequest request) {
        return ApiResult.success(cmsTemplateService.createTemplateFile(request.theme(), request.path(), request.content()));
    }

    @DeleteMapping("/file")
    @Operation(summary = "删除模板文件", description = "删除非核心入口模板文件")
    @OperLog(title = "删除模板文件", businessType = BusinessType.DELETE, isSaveResponseData = false)
    @RequirePermission("cms:template:edit")
    public ApiResult<Boolean> delete(
            @RequestParam("path") String path,
            @RequestParam(value = "theme", required = false) String theme) {
        return ApiResult.success(cmsTemplateService.deleteTemplateFile(theme, path));
    }

    @PostMapping("/reset-defaults")
    @Operation(summary = "重置默认模板", description = "使用内置主题覆盖恢复当前主题工作区")
    @OperLog(title = "重置默认模板", businessType = BusinessType.UPDATE, isSaveResponseData = false)
    @RequirePermission("cms:template:reset")
    public ApiResult<Boolean> resetDefaults(
            @RequestParam(value = "theme", required = false) String theme) {
        return ApiResult.success(cmsTemplateService.resetDefaultTemplates(theme));
    }

    @PostMapping("/preview")
    @Operation(summary = "实时数据预览模板", description = "结合指定主题与当前编辑中的模板源码及数据库真实数据渲染预览 HTML")
    @OperLog(title = "实时数据预览模板", businessType = BusinessType.QUERY, isSaveResponseData = false)
    @RequirePermission("cms:template:view")
    public ApiResult<TemplatePreviewResponse> preview(@RequestBody TemplatePreviewRequest request) {
        String html = cmsTemplateService.previewTemplateWithData(
                request.theme(),
                request.path(),
                request.content(),
                request.previewType(),
                request.targetId()
        );
        return ApiResult.success(new TemplatePreviewResponse(html));
    }

    @PostMapping("/publish")
    @Operation(summary = "发布静态站点", description = "默认执行数据驱动全站静态化构建（SITE_BUILD），可选 TEMPLATE_COPY 仅拷贝模板目录")
    @OperLog(title = "发布模板站点", businessType = BusinessType.OTHER, isSaveResponseData = false)
    @RequirePermission("cms:template:publish")
    public ApiResult<CmsTemplateService.PublishResult> publish(
            @RequestParam(value = "mode", defaultValue = "SITE_BUILD") String mode,
            @RequestParam(value = "theme", required = false) String theme) {
        return ApiResult.success(cmsTemplateService.publishCurrentTemplate(mode, theme));
    }

    @GetMapping("/publish/history")
    @Operation(summary = "分页查询发布记录", description = "按创建时间倒序查询模板发布记录")
    @OperLog(title = "分页查询发布记录", businessType = BusinessType.QUERY, isSaveResponseData = false)
    @RequirePermission("cms:template:view")
    public ApiResult<Page<CmsTemplatePublishRecord>> publishHistory(
            @RequestParam(value = "pageNumber", defaultValue = "1") int pageNumber,
            @RequestParam(value = "pageSize", defaultValue = "10") int pageSize) {
        return ApiResult.success(cmsTemplateService.pagePublishHistory(pageNumber, pageSize));
    }

    public record ThemeCreateRequest(
            @NotBlank(message = "主题编码不能为空") String code,
            String name,
            String description,
            String sourceTheme) {
    }

    public record TemplateSaveRequest(@NotBlank(message = "模板路径不能为空") String path, String content, String theme) {
    }

    public record TemplatePreviewRequest(String path, String content, String previewType, String targetId, String theme) {
    }

    public record TemplatePreviewResponse(String html) {
    }
}
