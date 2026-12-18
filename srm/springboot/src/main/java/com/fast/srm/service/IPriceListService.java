package com.fast.srm.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.PriceList;

/**
 * 采购价目 service接口
 */
public interface IPriceListService {
    /**
     * 分页查询价目列表
     * @param page 分页对象
     * @param query 查询参数
     * @return 分页结果
     */
    Page<PriceList> selectPriceListList(Page<PriceList> page, PriceList query);

    /**
     * 根据ID查询价目详情
     * @param priceId 价目ID
     * @return 价目信息
     */
    PriceList selectPriceListById(Long priceId);

    /**
     * 新增价目（校验供应商状态、物料存在与有效期不重叠）
     * @param priceList 价目信息
     * @return 影响行数
     */
    int insertPriceList(PriceList priceList);

    /**
     * 修改价目（校验规则同新增，重叠校验排除自身）
     * @param priceList 价目信息
     * @return 影响行数
     */
    int updatePriceList(PriceList priceList);

    /**
     * 删除价目（物理删除，删除后不可恢复）
     * @param priceIds 价目ID数组
     * @return 影响行数
     */
    int deletePriceListByIds(Long[] priceIds);
}
