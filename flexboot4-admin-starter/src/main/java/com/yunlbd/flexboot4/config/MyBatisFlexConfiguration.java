package com.yunlbd.flexboot4.config;

import com.mybatisflex.core.FlexGlobalConfig;
import com.mybatisflex.core.table.TableManager;
import com.yunlbd.flexboot4.entity.ops.SysOperLog;
import com.yunlbd.flexboot4.entity.sys.BaseEntity;
import com.yunlbd.flexboot4.listener.GlobalDictSetListener;
import com.yunlbd.flexboot4.listener.MybatisInsertListener;
import com.yunlbd.flexboot4.listener.MybatisUpdateListener;
import com.yunlbd.flexboot4.mybatis.DynamicTableNameResolver;
import com.yunlbd.flexboot4.util.LogTableUtils;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
@MapperScan("com.yunlbd.flexboot4.mapper")
public class MyBatisFlexConfiguration {

    public MyBatisFlexConfiguration(ObjectProvider<DynamicTableNameResolver> tableNameResolversProvider) {

        MybatisInsertListener mybatisInsertListener = new MybatisInsertListener();
        MybatisUpdateListener mybatisUpdateListener = new MybatisUpdateListener();
        GlobalDictSetListener globalDictSetListener = new GlobalDictSetListener();
        FlexGlobalConfig config = FlexGlobalConfig.getDefaultConfig();

        // 设置 BaseEntity 类启用
        config.registerInsertListener(mybatisInsertListener, BaseEntity.class);
        config.registerUpdateListener(mybatisUpdateListener, BaseEntity.class);
        config.registerSetListener(globalDictSetListener, BaseEntity.class);
        config.registerSetListener(globalDictSetListener, SysOperLog.class);

        List<DynamicTableNameResolver> customResolvers = tableNameResolversProvider == null
                ? List.of()
                : tableNameResolversProvider.orderedStream().toList();

        // 组合式动态表名处理器：优先执行业务自定义解析器，再兜底执行操作日志季度分表
        TableManager.setDynamicTableProcessor(tableName -> {
            for (DynamicTableNameResolver resolver : customResolvers) {
                String resolved = resolver.resolve(tableName);
                if (resolved != null && !resolved.isBlank() && !resolved.equals(tableName)) {
                    return resolved;
                }
            }
            if (tableName.matches(".*_\\d{4}_q[1-4]$")) {
                return tableName;
            }
            if ("sys_oper_log".equals(tableName)) {
                return LogTableUtils.getCurrentQuarterTableName();
            }
            return tableName;
        });
    }
}
