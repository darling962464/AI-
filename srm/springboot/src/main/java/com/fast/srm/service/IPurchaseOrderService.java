package com.fast.srm.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.PurchaseOrder;

/**
 * 采购订单 Service 接口
 */
public interface IPurchaseOrderService {
    /**
     * 分页查询订单列表（非管理员只返回本人负责的数据）
     * @param page 分页对象
     * @param query 查询参数
     * @return 分页结果
     */
    Page<PurchaseOrder> selectOrderList(Page<PurchaseOrder> page, PurchaseOrder query);

    /**
     * 根据ID查询订单详情（含明细）
     * @param purchaseOrderId 订单ID
     * @return 采购订单
     */
    PurchaseOrder selectOrderById(Long purchaseOrderId);

    /**
     * 新增订单（系统生成单号，固定为草稿状态）
     * @param order 采购订单（含明细）
     * @return 影响行数
     */
    int insertOrder(PurchaseOrder order);

    /**
     * 修改订单（仅草稿可改，明细覆盖式保存）
     * @param order 采购订单（含明细）
     * @return 影响行数
     */
    int updateOrder(PurchaseOrder order);

    /**
     * 删除订单（仅草稿，物理删除，级联删除明细）
     * @param purchaseOrderIds 订单ID数组
     * @return 影响行数
     */
    int deleteOrderByIds(Long[] purchaseOrderIds);

    /**
     * 由定标结果生成订单草稿（带出中标供应商、报价明细与中标价格，同一询价单仅生成一次）
     * @param order 采购订单（含来源询价单ID）
     * @return 生成的采购订单
     */
    PurchaseOrder convertOrder(PurchaseOrder order);

    /**
     * 提交订单审批（草稿 → 待审批）
     * @param purchaseOrderId 订单ID
     * @return 影响行数
     */
    int submitOrder(Long purchaseOrderId);

    /**
     * 审批订单（仅超级管理员，通过置待发货、驳回退回草稿）
     * @param order 审批参数（订单ID、审批结果、审批意见）
     * @return 影响行数
     */
    int auditOrder(PurchaseOrder order);

    /**
     * 取消订单（草稿/待审批 → 已取消）
     * @param order 取消参数（订单ID）
     * @return 影响行数
     */
    int cancelOrder(PurchaseOrder order);

    /**
     * 关闭订单剩余数量（待发货 → 已关闭，原因必填）
     * @param order 关闭参数（订单ID、关闭原因）
     * @return 影响行数
     */
    int closeOrder(PurchaseOrder order);
}
