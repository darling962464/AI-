package com.fast.srm.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.Receipt;
import com.fast.srm.service.IReceiptService;
import com.fast.system.controller.BaseController;
import com.fast.system.domain.AjaxResult;
import com.fast.system.domain.TableDataInfo;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

/**
 * 收货单
 */
@RestController
@RequestMapping("/srm/receipt")
public class ReceiptController extends BaseController {
    @Resource
    private IReceiptService receiptService;

    /**
     * 查询收货单列表
     */
    @GetMapping("/selectReceiptList")
    public TableDataInfo selectReceiptList(Receipt query) {
        Page<Receipt> page = startPage();
        return getDataTable(receiptService.selectReceiptList(page, query));
    }

    /**
     * 根据ID查询收货单详情（含明细）
     */
    @GetMapping("/selectReceiptById/{receiptId}")
    public AjaxResult selectReceiptById(@PathVariable Long receiptId) {
        return success(receiptService.selectReceiptById(receiptId));
    }

    /**
     * 查询可收货订单列表（建单选择订单使用）
     */
    @GetMapping("/selectReceivableOrderList")
    public AjaxResult selectReceivableOrderList() {
        return success(receiptService.selectReceivableOrderList());
    }

    /**
     * 查询收货来源订单（订单头与明细，附可收数量）
     */
    @GetMapping("/selectReceiptSourceOrder/{orderId}")
    public AjaxResult selectReceiptSourceOrder(@PathVariable Long orderId) {
        return success(receiptService.selectReceiptSourceOrder(orderId));
    }

    /**
     * 新增收货单（保存即生效，回写订单累计收货与状态）
     */
    @PostMapping("/insertReceipt")
    public AjaxResult insertReceipt(@RequestBody Receipt receipt) {
        return toAjax(receiptService.insertReceipt(receipt));
    }
}
