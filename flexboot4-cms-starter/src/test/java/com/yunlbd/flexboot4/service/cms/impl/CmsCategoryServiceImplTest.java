package com.yunlbd.flexboot4.service.cms.impl;

import com.mybatisflex.core.query.QueryWrapper;
import com.yunlbd.flexboot4.common.exception.BusinessException;
import com.yunlbd.flexboot4.entity.cms.CmsCategory;
import com.yunlbd.flexboot4.mapper.CmsArticleMapper;
import com.yunlbd.flexboot4.mapper.CmsCategoryMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CmsCategoryServiceImplTest {

    private CmsCategoryMapper categoryMapper;
    private CmsArticleMapper articleMapper;
    private CmsCategoryServiceImpl service;

    @BeforeEach
    void setUp() throws Exception {
        categoryMapper = mock(CmsCategoryMapper.class);
        articleMapper = mock(CmsArticleMapper.class);
        service = new CmsCategoryServiceImpl(articleMapper);
        Field mapperField = com.mybatisflex.spring.service.impl.ServiceImpl.class.getDeclaredField("mapper");
        mapperField.setAccessible(true);
        mapperField.set(service, categoryMapper);
    }

    @Test
    void shouldRejectCyclicParentAndNonEmptyCategoryDeletion() {
        CmsCategory root = CmsCategory.builder().id("c1").categoryCode("news").categoryName("新闻").parentId(null).build();
        CmsCategory child = CmsCategory.builder().id("c2").categoryCode("sub").categoryName("子栏").parentId("c1").build();
        when(categoryMapper.selectOneById("c1")).thenReturn(root);
        when(categoryMapper.selectOneById("c2")).thenReturn(child);
        when(categoryMapper.selectCountByQuery(any(QueryWrapper.class))).thenReturn(0L);

        // 试图将 c1 的 parentId 设为子栏目 c2 -> 形成环，必须拦截
        CmsCategory cycleUpdate = CmsCategory.builder()
                .id("c1")
                .categoryName("新闻")
                .categoryCode("news")
                .parentId("c2")
                .build();
        assertThrows(BusinessException.class, () -> service.updateById(cycleUpdate, true));

        // 有子栏目时禁止删除
        when(categoryMapper.selectCountByQuery(any(QueryWrapper.class))).thenReturn(1L);
        assertThrows(BusinessException.class, () -> service.removeById("c1"));

        // 无子栏目也无文章时允许删除
        when(categoryMapper.selectCountByQuery(any(QueryWrapper.class))).thenReturn(0L);
        when(categoryMapper.deleteById("c1")).thenReturn(1);
        assertTrue(service.removeById("c1"));
    }
}
