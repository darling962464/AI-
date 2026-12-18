package com.fast.srm.controller;

import com.fast.srm.domain.SupplierFile;
import com.fast.srm.service.ISupplierFileService;
import com.fast.system.controller.BaseController;
import com.fast.system.domain.AjaxResult;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

/**
 * 供应商附件
 */
@RestController
@RequestMapping("/srm/supplierFile")
public class SupplierFileController extends BaseController {
    @Resource
    private ISupplierFileService supplierFileService;

    /**
     * 查询指定供应商的附件列表
     */
    @GetMapping("/selectFileList/{supplierId}")
    public AjaxResult selectFileList(@PathVariable Long supplierId) {
        return success(supplierFileService.selectFileList(supplierId));
    }

    /**
     * 新增供应商附件
     */
    @PostMapping("/insertFile")
    public AjaxResult insertFile(@RequestBody SupplierFile file) {
        return toAjax(supplierFileService.insertFile(file));
    }

    /**
     * 删除供应商附件
     */
    @DeleteMapping("/deleteFileByIds/{fileIds}")
    public AjaxResult deleteFileByIds(@PathVariable Long[] fileIds) {
        return toAjax(supplierFileService.deleteFileByIds(fileIds));
    }
}
