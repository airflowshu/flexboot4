package com.yunlbd.flexboot4.service.sys.impl;

import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.yunlbd.flexboot4.dto.SearchDto;
import com.yunlbd.flexboot4.entity.sys.BaseEntity;
import org.jspecify.annotations.NonNull;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;

import java.io.Serializable;
import java.util.Collection;
import java.util.List;

/**
 * 带自动查询缓存的通用业务层基类（适合字典、菜单、配置、角色等读多写少场景）。
 * <p>
 * 建议在子类上显式声明 {@code @CacheConfig(cacheNames = "xxx")}；
 * 若未显式声明，{@code DynamicCacheResolver} 会自动回退到实体表名或类名。
 */
public class CacheableBaseServiceImpl<M extends BaseMapper<T>, T extends BaseEntity> extends BaseServiceImpl<M, T> {

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean save(@NonNull T entity) {
        return super.save(entity);
    }

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean saveBatch(@NonNull Collection<T> entities) {
        return super.saveBatch(entities);
    }

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean saveOrUpdate(@NonNull T entity) {
        return super.saveOrUpdate(entity);
    }

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean remove(@NonNull QueryWrapper query) {
        return super.remove(query);
    }

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean removeById(@NonNull Serializable id) {
        return super.removeById(id);
    }

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean removeByIds(Collection<? extends Serializable> ids) {
        return super.removeByIds(ids);
    }

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean update(@NonNull T entity, @NonNull QueryWrapper query) {
        return super.update(entity, query);
    }

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean updateById(@NonNull T entity) {
        return super.updateById(entity);
    }

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean updateById(@NonNull T entity, boolean ignoreNulls) {
        return super.updateById(entity, ignoreNulls);
    }

    @Override
    @CacheEvict(allEntries = true, cacheResolver = "dynamicCacheResolver")
    public boolean updateBatch(Collection<T> entities, int batchSize) {
        return super.updateBatch(entities, batchSize);
    }

    @Override
    @Cacheable(keyGenerator = "versionedQueryKeyGenerator", cacheResolver = "dynamicCacheResolver")
    public T getById(Serializable id) {
        return super.getById(id);
    }

    @Override
    @Cacheable(keyGenerator = "versionedQueryKeyGenerator", cacheResolver = "dynamicCacheResolver")
    public T getOne(QueryWrapper query) {
        return super.getOne(query);
    }

    @Override
    @Cacheable(keyGenerator = "versionedQueryKeyGenerator", cacheResolver = "dynamicCacheResolver")
    public Page<T> pageWithRelations(SearchDto searchDto) {
        return super.pageWithRelations(searchDto);
    }

    @Override
    @Cacheable(keyGenerator = "versionedQueryKeyGenerator", cacheResolver = "dynamicCacheResolver")
    public List<T> listWithRelations(SearchDto searchDto) {
        return super.listWithRelations(searchDto);
    }

    @Override
    @Cacheable(keyGenerator = "versionedQueryKeyGenerator", cacheResolver = "dynamicCacheResolver")
    public List<T> listWithRelations(SearchDto searchDto, int maxSize) {
        return super.listWithRelations(searchDto, maxSize);
    }

    @Override
    @Cacheable(keyGenerator = "versionedQueryKeyGenerator", cacheResolver = "dynamicCacheResolver")
    public <R> R getOneAs(QueryWrapper query, Class<R> asType) {
        return super.getOneAs(query, asType);
    }

    @Override
    @Cacheable(keyGenerator = "versionedQueryKeyGenerator", cacheResolver = "dynamicCacheResolver")
    public List<T> list(QueryWrapper query) {
        return super.list(query);
    }

    @Override
    @Cacheable(keyGenerator = "versionedQueryKeyGenerator", cacheResolver = "dynamicCacheResolver")
    public <R> List<R> listAs(QueryWrapper query, Class<R> asType) {
        return super.listAs(query, asType);
    }

    @Override
    @Cacheable(keyGenerator = "versionedQueryKeyGenerator", cacheResolver = "dynamicCacheResolver")
    public long count(QueryWrapper query) {
        return super.count(query);
    }

    @Override
    @Cacheable(keyGenerator = "versionedQueryKeyGenerator", cacheResolver = "dynamicCacheResolver")
    public Page<T> page(Page<T> page, QueryWrapper query) {
        return super.page(page, query);
    }

    @Override
    @Cacheable(keyGenerator = "versionedQueryKeyGenerator", cacheResolver = "dynamicCacheResolver")
    public <R> Page<R> pageAs(Page<R> page, QueryWrapper query, Class<R> asType) {
        return super.pageAs(page, query, asType);
    }
}
