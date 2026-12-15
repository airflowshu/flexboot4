package com.yunlbd.flexboot4.dto.cms;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CmsArticleTagBindReq {
    @NotBlank(message = "文章ID不能为空")
    private String articleId;
    @NotBlank(message = "标签ID不能为空")
    private String tagId;
    private String remark;
}
