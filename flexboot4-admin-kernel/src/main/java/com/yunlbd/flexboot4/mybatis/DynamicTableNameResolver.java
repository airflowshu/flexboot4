package com.yunlbd.flexboot4.mybatis;

/**
 * Extension hook for composing MyBatis-Flex dynamic table name routing across
 * framework starters and business applications without overriding each other.
 */
@FunctionalInterface
public interface DynamicTableNameResolver {

    /**
     * Resolve physical table name. Return {@code null} or the original {@code tableName}
     * to delegate to the next resolver in the chain.
     */
    String resolve(String tableName);
}
