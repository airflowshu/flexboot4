package com.yunlbd.flexboot4.vo.cms;

import com.yunlbd.flexboot4.vo.sys.BaseAuditVO;
import com.yunlbd.flexboot4.vo.sys.SysFileSimpleVO;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class CmsSiteVO extends BaseAuditVO {
    private String siteName;
    private String siteSubtitle;
    private String siteUrl;
    private String logoFileId;
    private String faviconFileId;
    private String seoKeywords;
    private String seoDescription;
    private String copyright;
    private String icpNumber;
    private String themeColor;
    private Integer pageSize;
    private String heroTitle;
    private String heroSubtitle;
    private String heroCtaText;
    private String heroCtaUrl;
    private String footerLinksJson;
    private Boolean autoPublishSiteOnApprove;
    private Integer status;
    private String activeTheme;
    private SysFileSimpleVO logoFile;
    private SysFileSimpleVO faviconFile;
}
