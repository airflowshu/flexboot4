package com.yunlbd.flexboot4.dto.cms;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CmsCategoryCreateReq {
    private String parentId;

    @NotBlank(message = "栏目名称不能为空")
    @Size(max = 200, message = "栏目名称长度不能超过200个字符")
    private String categoryName;

    @NotBlank(message = "栏目编码不能为空")
    @Size(max = 100, message = "栏目编码长度不能超过100个字符")
    @Pattern(regexp = "^[a-zA-Z0-9_-]+$", message = "栏目编码仅支持字母、数字、中划线和下划线")
    private String categoryCode;

    private String description;
    private String coverFileId;
    private Integer sortOrder;
    private Integer status;
    private Boolean showInNav;
    @Size(max = 100, message = "模板名称长度不能超过100个字符")
    private String templateName;
    private String remark;
}
