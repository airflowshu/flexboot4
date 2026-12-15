package com.yunlbd.flexboot4.dto.cms;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CmsArticleFileCreateReq {
    @NotBlank(message = "请选择文章")
    private String articleId;
    @NotBlank(message = "请选择或上传附件")
    private String fileId;
    private Integer sortOrder;
    private String remark;
}
