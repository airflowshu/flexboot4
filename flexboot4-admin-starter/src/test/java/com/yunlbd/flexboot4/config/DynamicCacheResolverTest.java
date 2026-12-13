package com.yunlbd.flexboot4.config;

import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.BaseMapper;
import com.yunlbd.flexboot4.entity.sys.BaseEntity;
import com.yunlbd.flexboot4.service.sys.impl.CacheableBaseServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.cache.interceptor.BasicOperation;
import org.springframework.cache.interceptor.CacheOperationInvocationContext;

import java.lang.reflect.Method;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DynamicCacheResolverTest {

    private final DynamicCacheResolver resolver = new DynamicCacheResolver(new ConcurrentMapCacheManager());

    @Test
    void resolvesExplicitCacheConfigName() {
        AnnotatedService service = new AnnotatedService();
        assertThat(resolver.getCacheNames(context(service))).containsExactly("bizOrder");
    }

    @Test
    void fallsBackToEntityTableNameWhenCacheConfigMissing() {
        UnannotatedService service = new UnannotatedService();
        assertThat(resolver.getCacheNames(context(service))).containsExactly("biz_order");
    }

    @SuppressWarnings("unchecked")
    private static CacheOperationInvocationContext<?> context(Object target) {
        BasicOperation operation = mock(BasicOperation.class);
        when(operation.getCacheNames()).thenReturn(Collections.emptySet());
        CacheOperationInvocationContext<BasicOperation> ctx = mock(CacheOperationInvocationContext.class);
        when(ctx.getOperation()).thenReturn(operation);
        when(ctx.getTarget()).thenReturn(target);
        Method method = Object.class.getMethods()[0];
        when(ctx.getMethod()).thenReturn(method);
        return ctx;
    }

    @Table("biz_order")
    static class BizOrder extends BaseEntity {
    }

    interface BizOrderMapper extends BaseMapper<BizOrder> {
    }

    @CacheConfig(cacheNames = "bizOrder")
    static class AnnotatedService extends CacheableBaseServiceImpl<BizOrderMapper, BizOrder> {
    }

    static class UnannotatedService extends CacheableBaseServiceImpl<BizOrderMapper, BizOrder> {
    }
}
