package com.yunlbd.flexboot4.cache;

import com.mybatisflex.annotation.RelationManyToOne;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryWrapper;
import com.yunlbd.flexboot4.dto.SearchDto;
import com.yunlbd.flexboot4.entity.sys.BaseEntity;
import com.yunlbd.flexboot4.service.sys.impl.CacheableBaseServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VersionedQueryKeyGeneratorTest {
    @AfterEach
    void resetProvider() {
        TableVersions.setProvider(new TableVersionProvider() {
            @Override
            public long getVersion(String table) {
                return 0L;
            }

            @Override
            public long bumpVersion(String table) {
                return 0L;
            }
        });
    }

    @Test
    void keyChangesWhenTableVersionBumps() throws Exception {
        Map<String, Long> versions = new ConcurrentHashMap<>();
        TableVersions.setProvider(new TableVersionProvider() {
            @Override
            public long getVersion(String table) {
                return versions.getOrDefault(table, 0L);
            }

            @Override
            public long bumpVersion(String table) {
                return versions.merge(table, 1L, Long::sum);
            }
        });

        QueryWrapper qw = QueryWrapper.create().from("sys_user");

        VersionedQueryKeyGenerator kg = new VersionedQueryKeyGenerator();
        Method m = Dummy.class.getDeclaredMethod("list", QueryWrapper.class);

        String k1 = (String) kg.generate(new Dummy(), m, qw);
        TableVersions.bumpVersion("sys_user");
        String k2 = (String) kg.generate(new Dummy(), m, qw);

        assertNotEquals(k1, k2);
        assertTrue(k2.contains("sys_user="));
    }

    @Test
    void searchDtoKeyChangesWhenRelatedTableVersionBumps() throws Exception {
        Map<String, Long> versions = new ConcurrentHashMap<>();
        TableVersions.setProvider(new TableVersionProvider() {
            @Override
            public long getVersion(String table) {
                return versions.getOrDefault(table, 0L);
            }

            @Override
            public long bumpVersion(String table) {
                return versions.merge(table, 1L, Long::sum);
            }
        });

        VersionedQueryKeyGenerator kg = new VersionedQueryKeyGenerator();
        Method m = OrderService.class.getMethod("pageWithRelations", SearchDto.class);
        OrderService target = new OrderService();
        SearchDto searchDto = new SearchDto();

        String k1 = (String) kg.generate(target, m, searchDto);
        TableVersions.bumpVersion("biz_customer");
        String k2 = (String) kg.generate(target, m, searchDto);

        assertNotEquals(k1, k2);
        assertTrue(k2.contains("biz_order="));
        assertTrue(k2.contains("biz_customer=1"));
    }

    static class Dummy {
        @SuppressWarnings("unused")
        public void list(QueryWrapper queryWrapper) {
        }
    }

    @Table("biz_customer")
    static class Customer extends BaseEntity {
    }

    @Table("biz_order")
    static class Order extends BaseEntity {
        @RelationManyToOne(selfField = "customerId", targetField = "id")
        private Customer customer;
    }

    interface OrderMapper extends BaseMapper<Order> {
    }

    static class OrderService extends CacheableBaseServiceImpl<OrderMapper, Order> {
    }
}
