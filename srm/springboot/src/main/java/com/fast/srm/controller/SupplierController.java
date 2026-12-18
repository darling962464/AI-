package com.fast.srm.controller;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.write.style.column.LongestMatchColumnWidthStyleStrategy;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.Supplier;
import com.fast.srm.service.ISupplierService;
import com.fast.system.controller.BaseController;
import com.fast.system.domain.AjaxResult;
import com.fast.system.domain.TableDataInfo;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

/**
 * 供应商档案
 */
@RestController
@RequestMapping("/srm/supplier")
public class SupplierController extends BaseController {
    @Resource
    private ISupplierService supplierService;

    //导出表头（顺序与 SupplierServiceImpl 中每行数据顺序一致）
    private static final List<List<String>> EXPORT_HEAD = List.of(
            List.of("供应商编码"), List.of("供应商名称"), List.of("等级"), List.of("状态"),
            List.of("主联系人"), List.of("联系电话"), List.of("详细地址"), List.of("开户行"),
            List.of("银行账号"), List.of("账户名称"), List.of("负责采购员"), List.of("来源"),
            List.of("标签"), List.of("创建时间"), List.of("备注"));

    /**
     * 查询供应商列表
     */
    @GetMapping("/selectSupplierList")
    public TableDataInfo selectSupplierList(Supplier supplier) {
        Page<Supplier> page = startPage();
        return getDataTable(supplierService.selectSupplierList(page, supplier));
    }

    /**
     * 根据ID查询供应商详情
     */
    @GetMapping("/selectSupplierById/{supplierId}")
    public AjaxResult selectSupplierById(@PathVariable Long supplierId) {
        return success(supplierService.selectSupplierById(supplierId));
    }

    /**
     * 新增供应商
     */
    @PostMapping("/insertSupplier")
    public AjaxResult insertSupplier(@RequestBody Supplier supplier) {
        return toAjax(supplierService.insertSupplier(supplier));
    }

    /**
     * 修改供应商
     */
    @PutMapping("/updateSupplier")
    public AjaxResult updateSupplier(@RequestBody Supplier supplier) {
        return toAjax(supplierService.updateSupplier(supplier));
    }

    /**
     * 删除供应商
     */
    @DeleteMapping("/deleteSupplierByIds/{supplierIds}")
    public AjaxResult deleteSupplierByIds(@PathVariable Long[] supplierIds) {
        return toAjax(supplierService.deleteSupplierByIds(supplierIds));
    }

    /**
     * 导出供应商列表（按筛选条件导出为 Excel）
     */
    @GetMapping("/exportSupplier")
    public void exportSupplier(Supplier supplier, HttpServletResponse response) throws IOException {
        //查询导出数据（失败时响应未提交，由全局异常处理器返回 {code:500, msg} 提示）
        List<List<String>> rows = supplierService.selectSupplierExportData(supplier);
        //文件名：供应商档案_时间戳.xlsx，中文名需编码，避免下载乱码
        String fileName = URLEncoder.encode("供应商档案_" + new SimpleDateFormat("yyyyMMddHHmmss")
                .format(new Date()) + ".xlsx", StandardCharsets.UTF_8);
        //告诉浏览器返回的是 xlsx 文件
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        //以附件形式下载，并指定文件名
        response.setHeader("Content-Disposition", "attachment;filename=" + fileName);
        //创建 Excel 写入器，直接写出到响应流
        EasyExcel.write(response.getOutputStream())
                //设置表头
                .head(EXPORT_HEAD)
                //列宽自适应，避免中文表头显示不全
                .registerWriteHandler(new LongestMatchColumnWidthStyleStrategy())
                //设置工作表名称
                .sheet("供应商列表")
                //写入数据行
                .doWrite(rows);
    }
}
