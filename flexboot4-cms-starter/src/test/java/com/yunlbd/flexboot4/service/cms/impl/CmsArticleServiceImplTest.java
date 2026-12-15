package com.yunlbd.flexboot4.service.cms.impl;

import com.yunlbd.flexboot4.auth.CurrentUser;
import com.yunlbd.flexboot4.auth.CurrentUserProvider;
import com.yunlbd.flexboot4.common.exception.BusinessException;
import com.yunlbd.flexboot4.config.CmsRenderProperties;
import com.yunlbd.flexboot4.dto.SearchDto;
import com.yunlbd.flexboot4.entity.cms.ArticleStatusEnum;
import com.yunlbd.flexboot4.entity.cms.CmsArticle;
import com.yunlbd.flexboot4.entity.cms.CmsSite;
import com.yunlbd.flexboot4.mapper.CmsArticleMapper;
import com.yunlbd.flexboot4.mapper.CmsArticleTagMapper;
import com.yunlbd.flexboot4.service.cms.CmsContentSanitizer;
import com.yunlbd.flexboot4.service.cms.CmsSitePublishService;
import com.yunlbd.flexboot4.service.cms.CmsSiteService;
import com.yunlbd.flexboot4.service.cms.CmsTagService;
import com.yunlbd.flexboot4.service.cms.CmsTemplateRenderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.ObjectProvider;

import java.lang.reflect.Field;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CmsArticleServiceImplTest {

    private CmsTemplateRenderService templateRenderService;
    private CmsContentSanitizer contentSanitizer;
    private CmsRenderProperties renderProperties;
    private CurrentUserProvider currentUserProvider;
    private CmsArticleTagMapper articleTagMapper;
    private CmsTagService tagService;
    private CmsSiteService siteService;
    private CmsSitePublishService sitePublishService;
    private CmsArticleMapper articleMapper;
    private CmsArticleServiceImpl service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() throws Exception {
        templateRenderService = mock(CmsTemplateRenderService.class);
        contentSanitizer = new CmsContentSanitizerImpl();
        renderProperties = new CmsRenderProperties();
        currentUserProvider = mock(CurrentUserProvider.class);
        articleTagMapper = mock(CmsArticleTagMapper.class);
        tagService = mock(CmsTagService.class);
        siteService = mock(CmsSiteService.class);
        sitePublishService = mock(CmsSitePublishService.class);
        articleMapper = mock(CmsArticleMapper.class);

        ObjectProvider<CmsSitePublishService> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(sitePublishService);

        service = new CmsArticleServiceImpl(
                templateRenderService,
                contentSanitizer,
                renderProperties,
                currentUserProvider,
                articleTagMapper,
                tagService,
                siteService,
                provider
        );

        // 注入 MyBatis-Flex ServiceImpl 的 mapper 字段以支持单元测试
        Field mapperField = com.mybatisflex.spring.service.impl.ServiceImpl.class.getDeclaredField("mapper");
        mapperField.setAccessible(true);
        mapperField.set(service, articleMapper);

        when(siteService.getOrCreateDefaultSite()).thenReturn(
                CmsSite.builder().id("cms_site_default").autoPublishSiteOnApprove(true).build()
        );
    }

    @Test
    void shouldFilterNonAdminByUserIdInsteadOfUsername() {
        when(currentUserProvider.getUserId()).thenReturn("user-42");
        when(currentUserProvider.getUsername()).thenReturn("alice");
        when(currentUserProvider.getPermissionCodes()).thenReturn(List.of("cms:article:list"));
        when(currentUserProvider.currentUser()).thenReturn(new CurrentUser("user-42", "alice", List.of("cms:article:list")));
        when(articleMapper.paginateWithRelations(any(), any())).thenReturn(new com.mybatisflex.core.paginate.Page<>(1, 10));
        when(articleMapper.paginateAs(any(), any(), isNull())).thenReturn(new com.mybatisflex.core.paginate.Page<>(1, 10));

        SearchDto dto = new SearchDto();
        dto.setPageNumber(1);
        dto.setPageSize(10);
        service.pageWithPermissionFilter(dto);

        ArgumentCaptor<com.mybatisflex.core.query.QueryWrapper> qwCaptor =
                ArgumentCaptor.forClass(com.mybatisflex.core.query.QueryWrapper.class);
        verify(articleMapper).paginateAs(any(), qwCaptor.capture(), isNull());
        String sql = qwCaptor.getValue().toSQL();
        assertTrue(sql.contains("user-42"), "Expected userId filter in SQL: " + sql);
    }

    @Test
    void shouldTransitionStatusesAndTriggerSitePublish() {
        CmsArticle draft = CmsArticle.builder().id("a1").status(ArticleStatusEnum.DRAFT.name()).build();
        when(articleMapper.selectOneById("a1")).thenReturn(draft);
        when(articleMapper.update(any(CmsArticle.class), any(Boolean.class))).thenReturn(1);
        when(currentUserProvider.getUserId()).thenReturn("1");

        assertTrue(service.submitForReview("a1"));

        CmsArticle pending = CmsArticle.builder().id("a1").status(ArticleStatusEnum.PENDING.name()).build();
        when(articleMapper.selectOneById("a1")).thenReturn(pending);
        assertTrue(service.approveArticle("a1", "looks good"));
        verify(sitePublishService).publishSite();

        CmsArticle published = CmsArticle.builder().id("a1").status(ArticleStatusEnum.PUBLISHED.name()).build();
        when(articleMapper.selectOneById("a1")).thenReturn(published);
        assertThrows(BusinessException.class, () -> service.submitForReview("a1"));
        assertEquals(true, service.offlineArticle("a1"));
    }
}
