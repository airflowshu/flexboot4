package com.yunlbd.flexboot4.service.sys.impl;

import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.relation.RelationManager;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import com.yunlbd.flexboot4.cache.TableVersions;
import com.yunlbd.flexboot4.dto.SearchDto;
import com.yunlbd.flexboot4.entity.sys.BaseEntity;
import com.yunlbd.flexboot4.query.DefaultQueryWrapperBuilder;
import com.yunlbd.flexboot4.query.SearchDtoUtils;
import com.yunlbd.flexboot4.service.sys.IExtendedService;
import org.jspecify.annotations.NonNull;
import org.springframework.aop.framework.AopContext;
import org.springframework.core.ResolvableType;

import java.io.Serializable;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * 通用业务层实现基类（默认不启用 Redis 缓存，适合大多数高频写或强一致业务表）。
 * <p>
 * 如需开启基于表版本号的自动查询缓存（适合字典、菜单、配置等读多写少表），
 * 请继承 {@link CacheableBaseServiceImpl} 并在子类声明 {@code @CacheConfig(cacheNames = "xxx")}。
 */
public class BaseServiceImpl<M extends BaseMapper<T>, T extends BaseEntity> extends ServiceImpl<M, T> implements IExtendedService<T> {

    @Override
    public boolean save(@NonNull T entity) {
        boolean ok = super.save(entity);
        if (ok) {
            bumpVersionsOnWrite(entity.getClass());
        }
        return ok;
    }

    @Override
    public boolean saveBatch(@NonNull Collection<T> entities) {
        boolean ok = super.saveBatch(entities);
        if (ok) {
            Class<?> c = firstEntityClass(entities);
            bumpVersionsOnWrite(c != null ? c : resolveEntityClass());
        }
        return ok;
    }

    @Override
    public boolean saveOrUpdate(@NonNull T entity) {
        boolean ok = super.saveOrUpdate(entity);
        if (ok) {
            bumpVersionsOnWrite(entity != null ? entity.getClass() : resolveEntityClass());
        }
        return ok;
    }

    @Override
    public boolean remove(@NonNull QueryWrapper query) {
        boolean ok = super.remove(query);
        if (ok) {
            bumpVersionsOnWrite(resolveEntityClass());
        }
        return ok;
    }

    @Override
    public boolean removeById(@NonNull Serializable id) {
        boolean ok = super.removeById(id);
        if (ok) {
            bumpVersionsOnWrite(resolveEntityClass());
        }
        return ok;
    }

    @Override
    public boolean removeByIds(Collection<? extends Serializable> ids) {
        boolean ok = super.removeByIds(ids);
        if (ok) {
            bumpVersionsOnWrite(resolveEntityClass());
        }
        return ok;
    }

    @Override
    public boolean update(@NonNull T entity, @NonNull QueryWrapper query) {
        boolean ok = super.update(entity, query);
        if (ok) {
            bumpVersionsOnWrite(entity != null ? entity.getClass() : resolveEntityClass());
        }
        return ok;
    }

    @Override
    public boolean updateById(@NonNull T entity) {
        boolean ok = super.updateById(entity);
        if (ok) {
            bumpVersionsOnWrite(entity != null ? entity.getClass() : resolveEntityClass());
        }
        return ok;
    }

    @Override
    public boolean updateById(@NonNull T entity, boolean ignoreNulls) {
        boolean ok = super.updateById(entity, ignoreNulls);
        if (ok) {
            bumpVersionsOnWrite(entity != null ? entity.getClass() : resolveEntityClass());
        }
        return ok;
    }

    @Override
    public boolean updateBatch(Collection<T> entities, int batchSize) {
        boolean ok = super.updateBatch(entities, batchSize);
        if (ok) {
            Class<?> c = firstEntityClass(entities);
            bumpVersionsOnWrite(c != null ? c : resolveEntityClass());
        }
        return ok;
    }

    @Override
    public T getById(Serializable id) {
        T entity = super.getById(id);
        if (entity != null) {
            RelationManager.queryRelations(super.getMapper(), List.of(entity));
        }
        return entity;
    }

    @Override
    public T getOne(QueryWrapper query) {
        T one = super.getOne(query);
        if (one != null) {
            RelationManager.queryRelations(super.getMapper(), List.of(one));
        }
        return one;
    }

    /**
     * 带关系查询的分页查询方法
     */
    @Override
    public Page<T> pageWithRelations(SearchDto searchDto) {
        SearchDto normalized = searchDto == null ? new SearchDto() : searchDto;
        Class<?> entityClass = resolveEntityClass();
        Page<T> page = new Page<>(normalized.getPageNumber(), normalized.getPageSize());
        QueryWrapper queryWrapper = DefaultQueryWrapperBuilder.get().build(normalized, entityClass);
        Page<T> result = super.page(page, queryWrapper);
        if (SearchDtoUtils.hasQualifiedPaths(normalized)) {
            RelationManager.queryRelations(getMapper(), result.getRecords());
            SearchDtoUtils.filterRelationCollections(normalized, entityClass, result.getRecords());
        }
        return result;
    }

    /**
     * 带关系查询的列表查询方法（默认受 {@link #defaultMaxListSize()} 上限保护，防止大表无界查询 OOM）
     */
    @Override
    public List<T> listWithRelations(SearchDto searchDto) {
        return listWithRelations(searchDto, defaultMaxListSize());
    }

    protected int defaultMaxListSize() {
        return 2000;
    }

    @Override
    public List<T> listWithRelations(SearchDto searchDto, int maxSize) {
        SearchDto normalized = searchDto == null ? new SearchDto() : searchDto;
        Class<?> entityClass = resolveEntityClass();
        QueryWrapper queryWrapper = DefaultQueryWrapperBuilder.get().build(normalized, entityClass);
        if (maxSize > 0) {
            queryWrapper.limit(maxSize);
        }
        List<T> result = super.list(queryWrapper);
        if (SearchDtoUtils.hasQualifiedPaths(normalized)) {
            RelationManager.queryRelations(getMapper(), result);
            SearchDtoUtils.filterRelationCollections(normalized, entityClass, result);
        }
        return result;
    }

    @Override
    @Deprecated
    public List<T> listByIds(Collection<? extends Serializable> ids) {
        return super.listByIds(ids);
    }

    protected Collection<String> extraInvalidateTables() {
        return Collections.emptyList();
    }

    protected void bumpTableVersion(Class<?> entityClass) {
        bumpVersionsOnWrite(entityClass);
    }

    @SuppressWarnings("unchecked")
    protected IExtendedService<T> cacheProxy() {
        try {
            return (IExtendedService<T>) AopContext.currentProxy();
        } catch (IllegalStateException ignored) {
            return this;
        }
    }

    protected <S> S serviceProxy(Class<S> serviceType) {
        try {
            return serviceType.cast(AopContext.currentProxy());
        } catch (IllegalStateException ignored) {
            return serviceType.cast(this);
        }
    }

    protected void bumpVersionsOnWrite(Class<?> entityClass) {
        String base = tableName(entityClass);
        if (base != null && !base.isBlank()) {
            TableVersions.bumpVersion(base);
        }
        for (String t : extraInvalidateTables()) {
            if (t != null && !t.isBlank()) {
                TableVersions.bumpVersion(t);
            }
        }
    }

    protected static Class<?> firstEntityClass(Collection<?> entities) {
        if (entities == null || entities.isEmpty()) {
            return null;
        }
        Object first = entities.iterator().next();
        return first != null ? first.getClass() : null;
    }

    protected Class<?> resolveEntityClass() {
        try {
            return ResolvableType.forClass(getClass()).as(BaseServiceImpl.class).getGeneric(1).resolve();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String tableName(Class<?> entityClass) {
        if (entityClass == null) {
            return null;
        }
        Table t = entityClass.getAnnotation(Table.class);
        if (t != null && t.value() != null && !t.value().isBlank()) {
            return t.value();
        }
        return entityClass.getSimpleName();
    }
}
