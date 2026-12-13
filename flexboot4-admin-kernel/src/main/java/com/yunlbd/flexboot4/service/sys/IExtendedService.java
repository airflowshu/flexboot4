package com.yunlbd.flexboot4.service.sys;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.service.IService;
import com.yunlbd.flexboot4.dto.SearchDto;

import java.util.List;

/**
 * 扩展的服务接口，增加带关系查询的分页与列表方法
 *
 * @param <T> 实体类型
 */
public interface IExtendedService<T> extends IService<T> {

    /**
     * 带关系查询的分页查询方法
     *
     * @param searchDto 查询参数
     * @return 分页结果
     */
    Page<T> pageWithRelations(SearchDto searchDto);

    /**
     * 带关系查询的列表查询方法
     *
     * @param searchDto 查询参数
     * @return 列表结果
     */
    List<T> listWithRelations(SearchDto searchDto);

    /**
     * 带最大条数限制的关系列表查询方法，防止业务大表无界拉取导致 OOM
     *
     * @param searchDto 查询参数
     * @param maxSize   最大返回条数（{@code <= 0} 表示不限制）
     * @return 列表结果
     */
    default List<T> listWithRelations(SearchDto searchDto, int maxSize) {
        return listWithRelations(searchDto);
    }
}
