package com.yunlbd.flexboot4.dto.cms;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class CmsArticleUpdateReq {
    @NotBlank(message = "文章标题不能为空")
    @Size(max = 500, message = "文章标题长度不能超过500个字符")
    private String title;

    @Size(max = 200, message = "路径别名长度不能超过200个字符")
    @Pattern(regexp = "^$|^[a-zA-Z0-9_-]+$", message = "路径别名仅支持字母、数字、中划线和下划线")
    private String slug;

    @NotBlank(message = "请选择所属栏目")
    private String categoryId;

    @Size(max = 100, message = "作者长度不能超过100个字符")
    private String author;

    private String coverFileId;
    private String summary;
    private String content;
    private String status;
    private LocalDateTime publishTime;
    private String reviewerId;
    private LocalDateTime reviewTime;
    private String reviewComment;
    private Boolean isTop;
    private Boolean isRecommend;
    @Size(max = 200, message = "文章来源长度不能超过200个字符")
    private String source;
    @Size(max = 500, message = "SEO关键词长度不能超过500个字符")
    private String seoKeywords;
    @Size(max = 500, message = "SEO描述长度不能超过500个字符")
    private String seoDescription;
    private Integer sortOrder;
    private List<String> tagIds;
    private String remark;
}
