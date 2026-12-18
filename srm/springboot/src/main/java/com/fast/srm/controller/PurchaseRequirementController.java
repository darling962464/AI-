package com.fast.srm.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.PurchaseRequirement;
import com.fast.srm.service.IPurchaseRequirementService;
import com.fast.system.controller.BaseController;
import com.fast.system.domain.AjaxResult;
import com.fast.system.domain.TableDataInfo;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

/**
 * 采购申请
 */
@RestController
@RequestMapping("/srm/purchaseRequirement")
public class PurchaseRequirementController extends BaseController {
    @Resource
    private IPurchaseRequirementService purchaseRequirementService;

    /**
     * 查询采购申请列表
     */
    @GetMapping("/selectRequirementList")
    public TableDataInfo selectRequirementList(PurchaseRequirement query) {
        Page<PurchaseRequirement> page = startPage();
        return getDataTable(purchaseRequirementService.selectRequirementList(page, query));
    }

    /**
     * 根据ID查询采购申请详情（含明细）
     */
    @GetMapping("/selectRequirementById/{requirementId}")
    public AjaxResult selectRequirementById(@PathVariable Long requirementId) {
        return success(purchaseRequirementService.selectRequirementById(requirementId));
    }

    /**
     * 新增采购申请
     */
    @PostMapping("/insertRequirement")
    public AjaxResult insertRequirement(@RequestBody PurchaseRequirement requirement) {
        return toAjax(purchaseRequirementService.insertRequirement(requirement));
    }

    /**
     * 修改采购申请
     */
    @PutMapping("/updateRequirement")
    public AjaxResult updateRequirement(@RequestBody PurchaseRequirement requirement) {
        return toAjax(purchaseRequirementService.updateRequirement(requirement));
    }

    /**
     * 删除采购申请
     */
    @DeleteMapping("/deleteRequirementByIds/{requirementIds}")
    public AjaxResult deleteRequirementByIds(@PathVariable Long[] requirementIds) {
        return toAjax(purchaseRequirementService.deleteRequirementByIds(requirementIds));
    }

    /**
     * 提交审批
     */
    @PutMapping("/submitRequirement/{requirementId}")
    public AjaxResult submitRequirement(@PathVariable Long requirementId) {
        return toAjax(purchaseRequirementService.submitRequirement(requirementId));
    }

    /**
     * 审批采购申请（通过/驳回）
     */
    @PutMapping("/auditRequirement")
    public AjaxResult auditRequirement(@RequestBody PurchaseRequirement requirement) {
        return toAjax(purchaseRequirementService.auditRequirement(requirement));
    }
}
