package com.yunlbd.flexboot4.cache;

import com.mybatisflex.annotation.RelationManyToMany;
import com.mybatisflex.annotation.RelationManyToOne;
import com.mybatisflex.annotation.RelationOneToMany;
import com.mybatisflex.annotation.RelationOneToOne;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.yunlbd.flexboot4.dto.SearchDto;
import com.yunlbd.flexboot4.service.sys.impl.BaseServiceImpl;
import org.jspecify.annotations.NullMarked;
import org.springframework.aop.support.AopUtils;
import org.springframework.cache.interceptor.KeyGenerator;
import org.springframework.core.ResolvableType;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

public class VersionedQueryKeyGenerator implements KeyGenerator {

    private static final Map<Class<?>, Set<String>> ENTITY_TABLES_CACHE = new ConcurrentHashMap<>();

    @Override
    @NullMarked
    public Object generate(Object target, Method method, Object... params) {
        StringJoiner sj = new StringJoiner(":");
        sj.add(method.getName());

        Page<?> page = null;
        QueryWrapper query = null;
        boolean hasSearchDto = false;
        StringJoiner extraArgs = new StringJoiner("|");

        for (Object p : params) {
            if (p instanceof Page<?> pg) {
                page = pg;
            } else if (p instanceof QueryWrapper qw) {
                query = qw;
            } else {
                if (p instanceof SearchDto) {
                    hasSearchDto = true;
                }
                extraArgs.add(String.valueOf(p));
            }
        }

        if (page != null) {
            sj.add(String.valueOf(page.getPageSize()));
            sj.add(String.valueOf(page.getPageNumber()));
        }

        String sql = query != null ? query.toSQL() : null;
        Set<String> tables = new TreeSet<>(SqlTableNameExtractor.extractTables(sql));

        // 如果没有从 SQL 中提取到表名（如 getById / pageWithRelations(SearchDto)），推断主表及关联表名
        if (tables.isEmpty()) {
            Class<?> entityClass = inferEntityClass(target);
            if (entityClass != null) {
                if (hasSearchDto || "getById".equals(method.getName()) || "getOne".equals(method.getName())) {
                    tables.addAll(resolveEntityAndRelationTables(entityClass));
                } else {
                    tables.add(resolveTableName(entityClass));
                }
            } else {
                tables.add("unknown");
            }
        }

        sj.add(versionPart(tables));

        if (sql != null) {
            sj.add(sql);
        } else if (extraArgs.length() > 0) {
            sj.add(extraArgs.toString());
        }

        return sj.toString();
    }

    private static String versionPart(Set<String> tables) {
        if (tables == null || tables.isEmpty()) {
            return "ver0";
        }
        StringJoiner sj = new StringJoiner("|", "ver:", "");
        for (String t : tables) {
            sj.add(t + "=" + TableVersions.getVersion(t));
        }
        return sj.toString();
    }

    private static Class<?> inferEntityClass(Object target) {
        if (target == null) {
            return null;
        }
        Class<?> targetClass = AopUtils.getTargetClass(target);
        try {
            Class<?> resolved = ResolvableType.forClass(targetClass).as(BaseServiceImpl.class).getGeneric(1).resolve();
            if (resolved != null) {
                return resolved;
            }
        } catch (Throwable ignored) {
            // Fall through.
        }
        return null;
    }

    private static Set<String> resolveEntityAndRelationTables(Class<?> entityClass) {
        return ENTITY_TABLES_CACHE.computeIfAbsent(entityClass, VersionedQueryKeyGenerator::scanEntityTables);
    }

    private static Set<String> scanEntityTables(Class<?> entityClass) {
        Set<String> tables = new LinkedHashSet<>();
        tables.add(resolveTableName(entityClass));
        Class<?> current = entityClass;
        while (current != null && current != Object.class) {
            for (Field field : current.getDeclaredFields()) {
                RelationManyToMany m2m = field.getAnnotation(RelationManyToMany.class);
                if (m2m != null) {
                    if (!m2m.joinTable().isBlank()) {
                        tables.add(m2m.joinTable());
                    }
                    addTargetTable(tables, field);
                    continue;
                }
                if (field.isAnnotationPresent(RelationManyToOne.class)
                        || field.isAnnotationPresent(RelationOneToMany.class)
                        || field.isAnnotationPresent(RelationOneToOne.class)) {
                    addTargetTable(tables, field);
                }
            }
            current = current.getSuperclass();
        }
        return Set.copyOf(tables);
    }

    private static void addTargetTable(Set<String> tables, Field field) {
        Class<?> fieldType = field.getType();
        if (Collection.class.isAssignableFrom(fieldType)) {
            Class<?> elementType = ResolvableType.forField(field).asCollection().getGeneric(0).resolve();
            if (elementType != null && elementType.isAnnotationPresent(Table.class)) {
                tables.add(resolveTableName(elementType));
            }
            return;
        }
        if (fieldType.isAnnotationPresent(Table.class)) {
            tables.add(resolveTableName(fieldType));
        }
    }

    private static String resolveTableName(Class<?> entityClass) {
        Table tableAnnotation = entityClass.getAnnotation(Table.class);
        if (tableAnnotation != null && tableAnnotation.value() != null && !tableAnnotation.value().isBlank()) {
            return tableAnnotation.value();
        }
        return entityClass.getSimpleName();
    }
}
