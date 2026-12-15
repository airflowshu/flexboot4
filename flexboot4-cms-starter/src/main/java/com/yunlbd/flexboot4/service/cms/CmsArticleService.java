package com.yunlbd.flexboot4.service.cms;

import com.mybatisflex.core.paginate.Page;
import com.yunlbd.flexboot4.common.annotation.BumpTableVersion;
import com.yunlbd.flexboot4.dto.SearchDto;
import com.yunlbd.flexboot4.entity.cms.CmsArticle;
import com.yunlbd.flexboot4.service.sys.IExtendedService;

public interface CmsArticleService extends IExtendedService<CmsArticle> {

    /**
     * 分页查询文章列表（带权限过滤）
     * - 管理员（超管或拥有 cms:article:review / cms:article:publish）：查看所有文章
     * - 普通用户：只能查看自己创建的文章（create_by = userId）
     */
    Page<CmsArticle> pageWithPermissionFilter(SearchDto searchDto);

    /**
     * 提交文章审核
     */
    boolean submitForReview(String articleId);

    /**
     * 审核通过文章并发布
     */
    boolean approveArticle(String articleId, String reviewComment);

    /**
     * 驳回文章
     */
    boolean rejectArticle(String articleId, String reviewComment);

    /**
     * 直接发布文章（管理员权限）
     */
    boolean publishArticle(String articleId);

    /**
     * 下线已发布文章
     */
    boolean offlineArticle(String articleId);

    /**
     * 增加文章浏览量
     */
    @BumpTableVersion(CmsArticle.class)
    boolean incrementViewCount(String articleId);

    /**
     * 生成文章预览静态页
     */
    String renderPreviewPage(String articleId);

    /**
     * 为已发布文章生成静态页
     */
    String renderPublishedPage(String articleId);
}
