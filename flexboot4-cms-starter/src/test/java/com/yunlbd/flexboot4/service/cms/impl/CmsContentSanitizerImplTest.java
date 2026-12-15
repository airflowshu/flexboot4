package com.yunlbd.flexboot4.service.cms.impl;

import com.yunlbd.flexboot4.entity.cms.CmsArticle;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class CmsContentSanitizerImplTest {

    private final CmsContentSanitizerImpl sanitizer = new CmsContentSanitizerImpl();

    @Test
    void shouldRemoveScriptAndMaskSensitiveText() {
        CmsArticle article = CmsArticle.builder()
                .title("<script>alert(1)</script>测试标题")
                .summary("联系邮箱 test.user@example.com")
                .content("<p>手机号 13812345678</p><script>alert('xss')</script>")
                .build();

        sanitizer.sanitizeForPersistence(article);

        Assertions.assertFalse(article.getTitle().contains("script"));
        Assertions.assertTrue(article.getSummary().contains("t****@example.com"));
        Assertions.assertFalse(article.getContent().contains("<script>"));
        Assertions.assertTrue(article.getContent().contains("138****5678"));
    }

    @Test
    void shouldPreserveRelativeMediaUrlsAndCodeBlockExamples() {
        CmsArticle article = CmsArticle.builder()
                .title("相对路径与代码块保留测试")
                .content("""
                        <p>正文图片：<img src="/api/public/cms/media/file-123" data-cms-file-id="file-123" alt="demo"></p>
                        <p>公开桶图片：<img src="/public-files/1/files/demo.png" alt="pub"></p>
                        <pre><code class="language-bash">git config user.email "dev@example.com"</code></pre>
                        """)
                .build();

        sanitizer.sanitizeForPersistence(article);

        Assertions.assertTrue(article.getContent().contains("/api/public/cms/media/file-123"));
        Assertions.assertTrue(article.getContent().contains("data-cms-file-id=\"file-123\""));
        Assertions.assertTrue(article.getContent().contains("/public-files/1/files/demo.png"));
        Assertions.assertTrue(article.getContent().contains("dev@example.com"));
    }
}
