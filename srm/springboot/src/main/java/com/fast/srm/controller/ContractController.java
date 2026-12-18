package com.fast.srm.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.Contract;
import com.fast.srm.service.IContractService;
import com.fast.system.controller.BaseController;
import com.fast.system.domain.AjaxResult;
import com.fast.system.domain.TableDataInfo;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

/**
 * 采购合同
 */
@RestController
@RequestMapping("/srm/contract")
public class ContractController extends BaseController {
    @Resource
    private IContractService contractService;

    /**
     * 查询合同列表
     */
    @GetMapping("/selectContractList")
    public TableDataInfo selectContractList(Contract query) {
        Page<Contract> page = startPage();
        return getDataTable(contractService.selectContractList(page, query));
    }

    /**
     * 根据ID查询合同详情
     */
    @GetMapping("/selectContractById/{contractId}")
    public AjaxResult selectContractById(@PathVariable Long contractId) {
        return success(contractService.selectContractById(contractId));
    }

    /**
     * 新增合同（草稿）
     */
    @PostMapping("/insertContract")
    public AjaxResult insertContract(@RequestBody Contract contract) {
        return toAjax(contractService.insertContract(contract));
    }

    /**
     * 修改合同（仅草稿）
     */
    @PutMapping("/updateContract")
    public AjaxResult updateContract(@RequestBody Contract contract) {
        return toAjax(contractService.updateContract(contract));
    }

    /**
     * 删除合同（仅草稿，物理删除）
     */
    @DeleteMapping("/deleteContractByIds/{contractIds}")
    public AjaxResult deleteContractByIds(@PathVariable Long[] contractIds) {
        return toAjax(contractService.deleteContractByIds(contractIds));
    }

    /**
     * 由定标结果生成合同草稿（返回生成的合同）
     */
    @PostMapping("/convertContract")
    public AjaxResult convertContract(@RequestBody Contract contract) {
        return success(contractService.convertContract(contract));
    }

    /**
     * 提交合同审批
     */
    @PutMapping("/submitContract/{contractId}")
    public AjaxResult submitContract(@PathVariable Long contractId) {
        return toAjax(contractService.submitContract(contractId));
    }

    /**
     * 审批合同（通过/驳回）
     */
    @PutMapping("/auditContract")
    public AjaxResult auditContract(@RequestBody Contract contract) {
        return toAjax(contractService.auditContract(contract));
    }

    /**
     * 登记合同签署（待签署 → 已生效）
     */
    @PutMapping("/registerSign")
    public AjaxResult registerSign(@RequestBody Contract contract) {
        return toAjax(contractService.registerSign(contract));
    }

    /**
     * 终止合同（已生效 → 已终止）
     */
    @PutMapping("/terminateContract")
    public AjaxResult terminateContract(@RequestBody Contract contract) {
        return toAjax(contractService.terminateContract(contract));
    }

    /**
     * 作废合同（草稿 → 已作废）
     */
    @PutMapping("/cancelContract")
    public AjaxResult cancelContract(@RequestBody Contract contract) {
        return toAjax(contractService.cancelContract(contract));
    }
}
