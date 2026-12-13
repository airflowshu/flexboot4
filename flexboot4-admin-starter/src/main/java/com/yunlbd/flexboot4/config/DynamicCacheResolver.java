package com.yunlbd.flexboot4.config;

import com.mybatisflex.annotation.Table;
import com.yunlbd.flexboot4.service.sys.impl.BaseServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.support.AopUtils;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.interceptor.CacheOperationInvocationContext;
import org.springframework.cache.interceptor.SimpleCacheResolver;
import org.springframework.core.ResolvableType;
import org.springframework.core.annotation.AnnotationUtils;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 自定义 CacheResolver：
 * 优先解析方法/类上的 {@code @CacheConfig(cacheNames = ...)}；
 * 若子类遗漏声明，自动回退到实体表名或服务类名，避免运行时因空缓存名直接抛异常。
 */
@Slf4j
public class DynamicCacheResolver extends SimpleCacheResolver {

    private final Set<Class<?>> warnedFallbackTypes = ConcurrentHashMap.newKeySet();

    public DynamicCacheResolver(CacheManager cacheManager) {
        super(cacheManager);
    }

    @Override
    protected Collection<String> getCacheNames(CacheOperationInvocationContext<?> context) {
        Collection<String> cacheNames = super.getCacheNames(context);
        if (!cacheNames.isEmpty()) {
            return cacheNames;
        }

        Class<?> targetClass = AopUtils.getTargetClass(context.getTarget());
        CacheConfig cacheConfig = AnnotationUtils.findAnnotation(targetClass, CacheConfig.class);
        if (cacheConfig != null && cacheConfig.cacheNames().length > 0) {
            return Arrays.asList(cacheConfig.cacheNames());
        }

        String fallbackName = resolveFallbackCacheName(targetClass);
        if (warnedFallbackTypes.add(targetClass)) {
            log.warn("Missing @CacheConfig on {}, falling back to cache name '{}'", targetClass.getName(), fallbackName);
        }
        return List.of(fallbackName);
    }

    private String resolveFallbackCacheName(Class<?> targetClass) {
        try {
            Class<?> entityClass = ResolvableType.forClass(targetClass).as(BaseServiceImpl.class).getGeneric(1).resolve();
            if (entityClass != null) {
                Table table = entityClass.getAnnotation(Table.class);
                if (table != null && table.value() != null && !table.value().isBlank()) {
                    return table.value();
                }
                return entityClass.getSimpleName();
            }
        } catch (Throwable ignored) {
            // Fall through to service class name.
        }
        return targetClass.getSimpleName();
    }
}
