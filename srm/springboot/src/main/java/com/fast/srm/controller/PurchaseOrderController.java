package com.fast.srm.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.PurchaseOrder;
import com.fast.srm.service.IPurchaseOrderService;
import com.fast.system.controller.BaseController;
import com.fast.system.domain.AjaxResult;
import com.fast.system.domain.TableDataInfo;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

/**
 * 采购订单
 */
@RestController
@RequestMapping("/srm/order")
public class PurchaseOrderController extends BaseController {
    @Resource
    private IPurchaseOrderService purchaseOrderService;

    /**
     * 查询订单列表
     */
    @GetMapping("/selectOrderList")
    public TableDataInfo selectOrderList(PurchaseOrder query) {
        Page<PurchaseOrder> page = startPage();
        return getDataTable(purchaseOrderService.selectOrderList(page, query));
    }

    /**
     * 根据ID查询订单详情（含明细）
     */
    @GetMapping("/selectOrderById/{purchaseOrderId}")
    public AjaxResult selectOrderById(@PathVariable Long purchaseOrderId) {
        return success(purchaseOrderService.selectOrderById(purchaseOrderId));
    }

    /**
     * 新增订单（草稿）
     */
    @PostMapping("/insertOrder")
    public AjaxResult insertOrder(@RequestBody PurchaseOrder order) {
        return toAjax(purchaseOrderService.insertOrder(order));
    }

    /**
     * 修改订单（仅草稿）
     */
    @PutMapping("/updateOrder")
    public AjaxResult updateOrder(@RequestBody PurchaseOrder order) {
        return toAjax(purchaseOrderService.updateOrder(order));
    }

    /**
     * 删除订单（仅草稿，物理删除）
     */
    @DeleteMapping("/deleteOrderByIds/{purchaseOrderIds}")
    public AjaxResult deleteOrderByIds(@PathVariable Long[] purchaseOrderIds) {
        return toAjax(purchaseOrderService.deleteOrderByIds(purchaseOrderIds));
    }

    /**
     * 由定标结果生成订单草稿（返回生成的订单）
     */
    @PostMapping("/convertOrder")
    public AjaxResult convertOrder(@RequestBody PurchaseOrder order) {
        return success(purchaseOrderService.convertOrder(order));
    }

    /**
     * 提交订单审批（草稿 → 待审批）
     */
    @PutMapping("/submitOrder/{purchaseOrderId}")
    public AjaxResult submitOrder(@PathVariable Long purchaseOrderId) {
        return toAjax(purchaseOrderService.submitOrder(purchaseOrderId));
    }

    /**
     * 审批订单（仅超级管理员）
     */
    @PutMapping("/auditOrder")
    public AjaxResult auditOrder(@RequestBody PurchaseOrder order) {
        return toAjax(purchaseOrderService.auditOrder(order));
    }

    /**
     * 取消订单（草稿/待审批 → 已取消）
     */
    @PutMapping("/cancelOrder")
    public AjaxResult cancelOrder(@RequestBody PurchaseOrder order) {
        return toAjax(purchaseOrderService.cancelOrder(order));
    }

    /**
     * 关闭订单剩余数量（待发货 → 已关闭，原因必填）
     */
    @PutMapping("/closeOrder")
    public AjaxResult closeOrder(@RequestBody PurchaseOrder order) {
        return toAjax(purchaseOrderService.closeOrder(order));
    }
}
