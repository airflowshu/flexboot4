package com.yunlbd.flexboot4.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "cms.template")
public class CmsTemplateProperties {

    /**
     * 模板根目录。
     */
    private String rootDir = System.getProperty("user.home") + "/flexboot4-cms-pages/templates/default";

    /**
     * 预览时静态资源根地址。
     */
    private String assetBaseUrl = "http://localhost:8080";

    /**
     * 模板发布根目录。
     */
    private String publishDir = System.getProperty("user.home") + "/flexboot4-cms-pages/site-published";

    /**
     * 当模板目录为空时是否自动从 classpath 释放默认离线主题。
     */
    private boolean autoInitDefaultTheme = true;

    /**
     * 内置默认主题名（位于 classpath:cms-themes/<defaultTheme>/）。
     */
    private String defaultTheme = "default";

    /**
     * 多主题工作区根目录（留空时自动取 rootDir 的父目录，如 .../templates）。
     */
    private String themesDir;
}
