package com.fast.srm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.PurchaseOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 采购订单 Mapper
 */
@Mapper
public interface PurchaseOrderMapper extends BaseMapper<PurchaseOrder> {
    /**
     * 分页查询订单列表（关联查询采购员姓名）
     * @param page 分页对象
     * @param query 查询参数（含数据权限范围 buyerScopeId）
     * @return 分页结果
     */
    Page<PurchaseOrder> selectOrderList(@Param("page") Page<PurchaseOrder> page,
                                        @Param("query") PurchaseOrder query);

    /**
     * 根据ID查询订单详情（关联查询采购员与审批人姓名）
     * @param purchaseOrderId 订单ID
     * @return 采购订单
     */
    PurchaseOrder selectOrderById(@Param("purchaseOrderId") Long purchaseOrderId);

    /**
     * 查询指定前缀下当日最大订单号（用于生成流水号）
     * @param prefix 单号前缀，如 PO20261130
     * @return 最大单号，无数据时返回 null
     */
    String selectMaxOrderNo(@Param("prefix") String prefix);
}
