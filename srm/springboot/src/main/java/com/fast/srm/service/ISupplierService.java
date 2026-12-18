package com.fast.srm.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.Supplier;

import java.util.List;

/**
 * 供应商档案 service接口
 */
public interface ISupplierService {
    /**
     * 分页查询供应商列表
     * @param page 分页对象
     * @param supplier 查询参数
     * @return 分页结果
     */
    Page<Supplier> selectSupplierList(Page<Supplier> page, Supplier supplier);

    /**
     * 按筛选条件查询导出数据（复用列表查询，超过 1 万行拒绝导出）
     * @param supplier 查询参数
     * @return 每行对应一个字符串列表，列顺序与导出表头一致
     */
    List<List<String>> selectSupplierExportData(Supplier supplier);

    /**
     * 根据ID查询供应商详情
     * @param supplierId 供应商ID
     * @return 供应商信息
     */
    Supplier selectSupplierById(Long supplierId);

    /**
     * 新增供应商（系统生成编码，状态与等级取默认值）
     * @param supplier 供应商信息
     * @return 影响行数
     */
    int insertSupplier(Supplier supplier);

    /**
     * 修改供应商（编码、状态、等级不允许修改）
     * @param supplier 供应商信息
     * @return 影响行数
     */
    int updateSupplier(Supplier supplier);

    /**
     * 删除供应商（物理删除）
     * @param supplierIds 供应商ID数组
     * @return 影响行数
     */
    int deleteSupplierByIds(Long[] supplierIds);
}
