package com.fast.srm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.Supplier;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 供应商档案 Mapper
 */
@Mapper
public interface SupplierMapper extends BaseMapper<Supplier> {
    /**
     * 分页查询供应商列表（关联查询负责采购员姓名）
     * @param page 分页对象
     * @param supplier 查询参数
     * @return 分页结果
     */
    Page<Supplier> selectSupplierList(@Param("page") Page<Supplier> page, @Param("supplier") Supplier supplier);

    /**
     * 根据ID查询供应商详情（关联查询负责采购员姓名）
     * @param supplierId 供应商ID
     * @return 供应商信息
     */
    Supplier selectSupplierById(@Param("supplierId") Long supplierId);
}
