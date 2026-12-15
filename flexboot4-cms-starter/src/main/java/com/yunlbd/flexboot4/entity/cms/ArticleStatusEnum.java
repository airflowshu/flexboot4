package com.yunlbd.flexboot4.entity.cms;

/**
 * 文章状态枚举
 */
public enum ArticleStatusEnum {
    /**
     * 草稿
     */
    DRAFT,

    /**
     * 待审核
     */
    PENDING,

    /**
     * 已发布
     */
    PUBLISHED,

    /**
     * 已驳回
     */
    REJECTED,

    /**
     * 已下线
     */
    OFFLINE
}
