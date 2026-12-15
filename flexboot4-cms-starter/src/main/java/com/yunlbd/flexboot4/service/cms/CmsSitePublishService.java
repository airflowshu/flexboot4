package com.yunlbd.flexboot4.service.cms;

import com.yunlbd.flexboot4.entity.cms.CmsArticle;

import java.nio.file.Path;
import java.util.List;

public interface CmsSitePublishService {

    List<String> BUILTIN_THEMES = List.of("default", "editorial", "tech-dark");

    /**
     * 确保默认主题（及首次启动时所有内置主题）已释放到工作区目录（forceReset=true 时强制覆盖恢复默认主题）
     */
    void ensureDefaultThemeInitialized(boolean forceReset);

    /**
     * 确保指定主题已初始化到工作区（对内置主题支持按需释放与 forceReset 重置）
     */
    void ensureThemeInitialized(String themeCode, boolean forceReset);

    /**
     * 解析当前站点配置启用的主题编码（默认 default）
     */
    String resolveActiveThemeCode();

    /**
     * 解析多主题工作区根目录（如 ~/flexboot4-cms-pages/templates）
     */
    Path resolveThemesBaseDir();

    /**
     * 解析指定主题对应的工作区目录路径并做合法性校验
     */
    Path resolveThemeDir(String themeCode);

    /**
     * 判断是否为框架内置主题编码
     */
    boolean isBuiltinTheme(String themeCode);

    /**
     * 基于当前站点启用主题与数据库真实内容构建完整静态网站并生成 ZIP 发布包
     */
    CmsTemplateService.PublishResult publishSite();

    /**
     * 基于指定主题编码与数据库真实内容构建完整静态网站并生成 ZIP 发布包
     */
    CmsTemplateService.PublishResult publishSite(String themeCode);

    /**
     * 使用当前站点主题与栏目导航上下文渲染单篇文章预览页，返回静态访问相对 URL
     */
    String renderArticlePreview(CmsArticle article);

    /**
     * 使用当前启用主题渲染模板实时预览 HTML
     */
    String renderTemplatePreview(String relativePath, String rawContent, String previewType, String targetId);

    /**
     * 使用指定主题与当前编辑中的模板源码渲染实时预览 HTML
     */
    String renderTemplatePreview(String themeCode, String relativePath, String rawContent, String previewType, String targetId);
}
