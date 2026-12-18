package com.fast.srm.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.Inquiry;
import com.fast.srm.service.IInquiryService;
import com.fast.system.controller.BaseController;
import com.fast.system.domain.AjaxResult;
import com.fast.system.domain.TableDataInfo;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

/**
 * 询价单
 */
@RestController
@RequestMapping("/srm/inquiry")
public class InquiryController extends BaseController {
    @Resource
    private IInquiryService inquiryService;

    /**
     * 查询询价单列表
     */
    @GetMapping("/selectInquiryList")
    public TableDataInfo selectInquiryList(Inquiry query) {
        Page<Inquiry> page = startPage();
        return getDataTable(inquiryService.selectInquiryList(page, query));
    }

    /**
     * 根据ID查询询价单详情（含明细）
     */
    @GetMapping("/selectInquiryById/{inquiryId}")
    public AjaxResult selectInquiryById(@PathVariable Long inquiryId) {
        return success(inquiryService.selectInquiryById(inquiryId));
    }

    /**
     * 新增询价单
     */
    @PostMapping("/insertInquiry")
    public AjaxResult insertInquiry(@RequestBody Inquiry inquiry) {
        return toAjax(inquiryService.insertInquiry(inquiry));
    }

    /**
     * 修改询价单
     */
    @PutMapping("/updateInquiry")
    public AjaxResult updateInquiry(@RequestBody Inquiry inquiry) {
        return toAjax(inquiryService.updateInquiry(inquiry));
    }

    /**
     * 删除询价单
     */
    @DeleteMapping("/deleteInquiryByIds/{inquiryIds}")
    public AjaxResult deleteInquiryByIds(@PathVariable Long[] inquiryIds) {
        return toAjax(inquiryService.deleteInquiryByIds(inquiryIds));
    }

    /**
     * 查询询价单的受邀供应商列表
     */
    @GetMapping("/selectInquirySupplierList/{inquiryId}")
    public AjaxResult selectInquirySupplierList(@PathVariable Long inquiryId) {
        return success(inquiryService.selectInquirySupplierList(inquiryId));
    }

    /**
     * 邀请供应商整单保存（仅草稿）
     */
    @PostMapping("/saveInquirySuppliers")
    public AjaxResult saveInquirySuppliers(@RequestBody Inquiry inquiry) {
        return toAjax(inquiryService.saveInquirySuppliers(inquiry));
    }

    /**
     * 发布询价单（草稿 → 报价中）
     */
    @PutMapping("/publishInquiry/{inquiryId}")
    public AjaxResult publishInquiry(@PathVariable Long inquiryId) {
        return toAjax(inquiryService.publishInquiry(inquiryId));
    }

    /**
     * 截止报价（报价中 → 已截止）
     */
    @PutMapping("/closeQuote/{inquiryId}")
    public AjaxResult closeQuote(@PathVariable Long inquiryId) {
        return toAjax(inquiryService.closeQuote(inquiryId));
    }

    /**
     * 流标（已截止 → 已流标，须填写原因）
     */
    @PutMapping("/failInquiry")
    public AjaxResult failInquiry(@RequestBody Inquiry inquiry) {
        return toAjax(inquiryService.failInquiry(inquiry));
    }

    /**
     * 关闭询价单（草稿/报价中 → 已关闭，须填写原因）
     */
    @PutMapping("/cancelInquiry")
    public AjaxResult cancelInquiry(@RequestBody Inquiry inquiry) {
        return toAjax(inquiryService.cancelInquiry(inquiry));
    }

    /**
     * 定标（已截止 → 已定标，整单选定一家中标供应商）
     */
    @PutMapping("/awardInquiry")
    public AjaxResult awardInquiry(@RequestBody Inquiry inquiry) {
        return toAjax(inquiryService.awardInquiry(inquiry));
    }

    /**
     * 采购申请转询价（生成询价草稿，返回生成的询价单号）
     */
    @PostMapping("/convertInquiry")
    public AjaxResult convertInquiry(@RequestBody Inquiry inquiry) {
        //执行转询价并返回影响行数
        AjaxResult ajax = toAjax(inquiryService.convertInquiry(inquiry));
        //附加生成的询价单号，便于前端提示
        ajax.put("inquiryNo", inquiry.getInquiryNo());
        //返回结果
        return ajax;
    }
}
