package com.yunlbd.flexboot4.entity.cms;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.RelationOneToOne;
import com.mybatisflex.annotation.Table;
import com.yunlbd.flexboot4.entity.sys.BaseEntity;
import com.yunlbd.flexboot4.entity.sys.SysFile;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * CMS 站点配置实体
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Table("cms_site")
@Schema(name = "CmsSite", description = "CMS站点配置")
public class CmsSite extends BaseEntity {

    @Schema(title = "站点名称")
    private String siteName;

    @Schema(title = "站点副标题")
    private String siteSubtitle;

    @Schema(title = "站点对外访问地址")
    private String siteUrl;

    @Schema(title = "Logo 文件ID")
    private String logoFileId;

    @Schema(title = "Favicon 文件ID")
    private String faviconFileId;

    @Schema(title = "SEO 关键词")
    private String seoKeywords;

    @Schema(title = "SEO 描述")
    private String seoDescription;

    @Schema(title = "版权信息")
    private String copyright;

    @Schema(title = "ICP 备案号")
    private String icpNumber;

    @Schema(title = "主题主色调")
    private String themeColor;

    @Schema(title = "每页文章条数")
    private Integer pageSize;

    @Schema(title = "首页 Hero 大标题")
    private String heroTitle;

    @Schema(title = "首页 Hero 副标题")
    private String heroSubtitle;

    @Schema(title = "首页 Hero 按钮文案")
    private String heroCtaText;

    @Schema(title = "首页 Hero 按钮链接")
    private String heroCtaUrl;

    @Schema(title = "页脚快捷链接 JSON")
    private String footerLinksJson;

    @Schema(title = "审核通过/发布时是否自动重发布静态站点")
    private Boolean autoPublishSiteOnApprove;

    @Schema(title = "站点状态：0-维护，1-启用")
    private Integer status;

    @Schema(title = "当前启用的静态站点主题编码")
    private String activeTheme;

    @Schema(title = "Logo 文件对象", accessMode = Schema.AccessMode.READ_ONLY)
    @RelationOneToOne(selfField = "logoFileId", targetField = "id")
    @Column(ignore = true)
    private SysFile logoFile;

    @Schema(title = "Favicon 文件对象", accessMode = Schema.AccessMode.READ_ONLY)
    @RelationOneToOne(selfField = "faviconFileId", targetField = "id")
    @Column(ignore = true)
    private SysFile faviconFile;
}
