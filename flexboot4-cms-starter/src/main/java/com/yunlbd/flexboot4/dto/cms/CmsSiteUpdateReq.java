package com.yunlbd.flexboot4.dto.cms;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CmsSiteUpdateReq {
    @NotBlank(message = "站点名称不能为空")
    @Size(max = 200, message = "站点名称长度不能超过200个字符")
    private String siteName;

    @Size(max = 300, message = "站点副标题长度不能超过300个字符")
    private String siteSubtitle;

    @Size(max = 500, message = "站点地址长度不能超过500个字符")
    private String siteUrl;

    private String logoFileId;

    private String faviconFileId;

    @Size(max = 500, message = "SEO 关键词长度不能超过500个字符")
    private String seoKeywords;

    private String seoDescription;

    @Size(max = 300, message = "版权信息长度不能超过300个字符")
    private String copyright;

    @Size(max = 120, message = "ICP备案号长度不能超过120个字符")
    private String icpNumber;

    @Size(max = 32, message = "主题色长度不能超过32个字符")
    private String themeColor;

    @Min(value = 1, message = "每页条数不能小于1")
    @Max(value = 50, message = "每页条数不能超过50")
    private Integer pageSize;

    @Size(max = 300, message = "Hero标题长度不能超过300个字符")
    private String heroTitle;

    private String heroSubtitle;

    @Size(max = 100, message = "Hero按钮文案长度不能超过100个字符")
    private String heroCtaText;

    @Size(max = 300, message = "Hero按钮链接长度不能超过300个字符")
    private String heroCtaUrl;

    private String footerLinksJson;

    private Boolean autoPublishSiteOnApprove;

    private Integer status;

    @Size(max = 64, message = "主题编码长度不能超过64个字符")
    private String activeTheme;

    private String remark;
}
