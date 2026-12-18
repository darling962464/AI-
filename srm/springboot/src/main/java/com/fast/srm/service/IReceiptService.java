package com.fast.srm.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.PurchaseOrder;
import com.fast.srm.domain.Receipt;

import java.util.List;

/**
 * 收货单 Service 接口
 */
public interface IReceiptService {
    /**
     * 分页查询收货单列表（非管理员只返回本人负责的数据）
     * @param page 分页对象
     * @param query 查询参数
     * @return 分页结果
     */
    Page<Receipt> selectReceiptList(Page<Receipt> page, Receipt query);

    /**
     * 根据ID查询收货单详情（含明细）
     * @param receiptId 收货单ID
     * @return 收货单
     */
    Receipt selectReceiptById(Long receiptId);

    /**
     * 查询可收货订单列表（已审批未完结且存在未收齐明细）
     * @return 订单列表
     */
    List<PurchaseOrder> selectReceivableOrderList();

    /**
     * 查询收货来源订单（订单头 + 明细行）
     * @param orderId 订单ID
     * @return 采购订单
     */
    PurchaseOrder selectReceiptSourceOrder(Long orderId);

    /**
     * 新增收货单（保存即生效，回写订单累计收货数量与状态）
     * @param receipt 收货单（含明细）
     * @return 影响行数
     */
    int insertReceipt(Receipt receipt);
}
