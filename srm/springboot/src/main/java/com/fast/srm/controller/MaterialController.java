package com.fast.srm.controller;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.ExcelWriter;
import com.alibaba.excel.write.metadata.WriteSheet;
import com.alibaba.excel.write.style.column.LongestMatchColumnWidthStyleStrategy;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.Material;
import com.fast.srm.domain.MaterialImportResult;
import com.fast.srm.service.IMaterialService;
import com.fast.system.controller.BaseController;
import com.fast.system.domain.AjaxResult;
import com.fast.system.domain.TableDataInfo;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 物料档案
 */
@RestController
@RequestMapping("/srm/material")
public class MaterialController extends BaseController {
    @Resource
    private IMaterialService materialService;

    //导出表头（顺序与 MaterialServiceImpl 中每行数据顺序一致）
    private static final List<List<String>> EXPORT_HEAD = List.of(
            List.of("物料编码"), List.of("物料名称"), List.of("规格型号"), List.of("单位"),
            List.of("所属分类"), List.of("关键件"), List.of("默认税率"), List.of("检验要求"),
            List.of("创建时间"), List.of("备注"));

    //导入模板表头（必须与 MaterialImportRow 的 @ExcelProperty 名称一致，顺序可不一致）
    private static final List<List<String>> IMPORT_HEAD = List.of(
            List.of("物料名称"), List.of("规格型号"), List.of("单位"), List.of("所属分类"),
            List.of("关键件"), List.of("默认税率"), List.of("检验要求"), List.of("备注"));

    /**
     * 查询物料列表
     */
    @GetMapping("/selectMaterialList")
    public TableDataInfo selectMaterialList(Material material) {
        Page<Material> page = startPage();
        return getDataTable(materialService.selectMaterialList(page, material));
    }

    /**
     * 根据ID查询物料详情
     */
    @GetMapping("/selectMaterialById/{materialId}")
    public AjaxResult selectMaterialById(@PathVariable Long materialId) {
        return success(materialService.selectMaterialById(materialId));
    }

    /**
     * 新增物料
     */
    @PostMapping("/insertMaterial")
    public AjaxResult insertMaterial(@RequestBody Material material) {
        return toAjax(materialService.insertMaterial(material));
    }

    /**
     * 修改物料
     */
    @PutMapping("/updateMaterial")
    public AjaxResult updateMaterial(@RequestBody Material material) {
        return toAjax(materialService.updateMaterial(material));
    }

    /**
     * 删除物料
     */
    @DeleteMapping("/deleteMaterialByIds/{materialIds}")
    public AjaxResult deleteMaterialByIds(@PathVariable Long[] materialIds) {
        return toAjax(materialService.deleteMaterialByIds(materialIds));
    }

    /**
     * 导出物料列表（按筛选条件导出为 Excel）
     */
    @GetMapping("/exportMaterial")
    public void exportMaterial(Material material, HttpServletResponse response) throws IOException {
        //查询导出数据（失败时响应未提交，由全局异常处理器返回 {code:500, msg} 提示）
        List<List<String>> rows = materialService.selectMaterialExportData(material);
        //文件名：物料档案_时间戳.xlsx，中文名需编码，避免下载乱码
        String fileName = URLEncoder.encode("物料档案_" + new SimpleDateFormat("yyyyMMddHHmmss")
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
                .sheet("物料列表")
                //写入数据行
                .doWrite(rows);
    }

    /**
     * 下载物料导入模板（含填写说明与可用分类）
     */
    @GetMapping("/importTemplate")
    public void importTemplate(HttpServletResponse response) throws IOException {
        //说明页表头
        List<List<String>> noteHead = List.of(List.of("字段"), List.of("是否必填"), List.of("填写说明"), List.of("示例"));
        //说明页内容（与导入校验规则保持一致）
        List<List<String>> noteRows = List.of(
                List.of("物料名称", "是", "最多 200 个字符", "六角螺栓"),
                List.of("规格型号", "否", "最多 255 个字符", "M6×20 304不锈钢"),
                List.of("单位", "是", "最多 20 个字符，如 个、件、kg", "个"),
                List.of("所属分类", "是", "填写末级分类全路径（层级用 / 分隔），或填写唯一的末级分类名称", "金属件 / 五金标准件 / 螺丝"),
                List.of("关键件", "否", "只能填写「是」或「否」，不填默认「否」", "是"),
                List.of("默认税率", "否", "0~100 的数字，可带 %，不填默认 13", "13"),
                List.of("检验要求", "关键件必填", "最多 500 个字符，非关键件填写将被忽略", "每批次附材质证明，螺纹通止规抽检"),
                List.of("备注", "否", "最多 500 个字符", "常备物料"),
                List.of("物料编码", "系统生成", "无需填写，保存后自动生成 MAT + 8 位编码", "MATxxxxxxxx"),
                List.of("填写须知", "-", "首行表头不可删除或改名；只读取第一张工作表；单次最多导入 2000 行；失败行不入库，可修正后仅把失败行放入新文件重新导入", "-"));
        //可用分类页：仅列启用状态的末级分类全路径（来自 Service，与导入校验口径一致）
        List<List<String>> categoryHead = List.of(List.of("可用分类（末级分类全路径）"));
        List<List<String>> categoryRows = new ArrayList<>();
        for (String path : materialService.selectMaterialImportCategoryPaths()) {
            categoryRows.add(List.of(path));
        }
        //文件名：物料档案导入模板_时间戳.xlsx，中文名需编码，避免下载乱码
        String fileName = URLEncoder.encode("物料档案导入模板_" + new SimpleDateFormat("yyyyMMddHHmmss")
                .format(new Date()) + ".xlsx", StandardCharsets.UTF_8);
        //告诉浏览器返回的是 xlsx 文件
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        //以附件形式下载，并指定文件名
        response.setHeader("Content-Disposition", "attachment;filename=" + fileName);
        //一个写入器输出多个工作表
        ExcelWriter writer = EasyExcel.write(response.getOutputStream()).build();
        try {
            //工作表1：导入数据页（只放表头，示例写在说明页，避免误导入）
            WriteSheet dataSheet = EasyExcel.writerSheet(0, "物料档案")
                    .head(IMPORT_HEAD)
                    .registerWriteHandler(new LongestMatchColumnWidthStyleStrategy())
                    .build();
            writer.write(List.of(), dataSheet);
            //工作表2：填写说明
            WriteSheet noteSheet = EasyExcel.writerSheet(1, "填写说明")
                    .head(noteHead)
                    .registerWriteHandler(new LongestMatchColumnWidthStyleStrategy())
                    .build();
            writer.write(noteRows, noteSheet);
            //工作表3：可用分类（用户可直接复制全路径到导入页）
            WriteSheet categorySheet = EasyExcel.writerSheet(2, "可用分类")
                    .head(categoryHead)
                    .registerWriteHandler(new LongestMatchColumnWidthStyleStrategy())
                    .build();
            writer.write(categoryRows, categorySheet);
        } finally {
            //无论成功失败都关闭写入器，释放临时文件
            writer.finish();
        }
    }

    /**
     * 导入物料（Excel 批量新增，成功行入库、失败行返回原因）
     */
    @PostMapping(value = "/importMaterial", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AjaxResult importMaterial(@RequestParam("file") MultipartFile file) {
        //未选择文件或文件为空
        if (file == null || file.isEmpty()) {
            throw new RuntimeException("请选择要导入的 Excel 文件");
        }
        //只接受 Excel 扩展名（EasyExcel 同时支持 xlsx 与 xls）
        String originalFilename = file.getOriginalFilename();
        String lowerName = originalFilename == null ? "" : originalFilename.toLowerCase(Locale.ROOT);
        if (!lowerName.endsWith(".xlsx") && !lowerName.endsWith(".xls")) {
            throw new RuntimeException("仅支持 .xlsx 或 .xls 格式的 Excel 文件");
        }
        //解析并导入，成功行入库、失败行返回原因
        MaterialImportResult result;
        try {
            result = materialService.importMaterial(file.getInputStream());
        } catch (IOException e) {
            //读取上传流失败（上传中断等）
            throw new RuntimeException("读取上传文件失败，请重试");
        }
        //附加字段平铺返回：成功数、失败数、失败明细
        return success()
                .put("successCount", result.getSuccessCount())
                .put("failCount", result.getFailCount())
                .put("failList", result.getFailList());
    }
}
