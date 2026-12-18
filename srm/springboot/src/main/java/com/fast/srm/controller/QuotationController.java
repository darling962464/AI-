package com.fast.srm.controller;

import com.fast.srm.domain.Quotation;
import com.fast.srm.service.IQuotationService;
import com.fast.system.controller.BaseController;
import com.fast.system.domain.AjaxResult;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

/**
 * 供应商报价
 */
@RestController
@RequestMapping("/srm/quotation")
public class QuotationController extends BaseController {
    @Resource
    private IQuotationService quotationService;

    /**
     * 查询询价单下的报价列表（含明细）
     */
    @GetMapping("/selectQuotationList/{inquiryId}")
    public AjaxResult selectQuotationList(@PathVariable Long inquiryId) {
        return success(quotationService.selectQuotationList(inquiryId));
    }

    /**
     * 保存报价（新增或覆盖，仅报价中且未截止）
     */
    @PostMapping("/saveQuotation")
    public AjaxResult saveQuotation(@RequestBody Quotation quotation) {
        return toAjax(quotationService.saveQuotation(quotation));
    }

    /**
     * 询价比价（物料横向对比 + 最低价/最快交期标识 + 综合得分排名）
     */
    @GetMapping("/selectComparison/{inquiryId}")
    public AjaxResult selectComparison(@PathVariable Long inquiryId) {
        return success(quotationService.selectComparison(inquiryId));
    }
}
