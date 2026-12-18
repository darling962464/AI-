package com.fast.srm.domain;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 物料导入行对象（非数据库实体）
 * 字段与导入模板《物料档案》工作表的 8 个表头一一对应，读取时按表头名称匹配
 */
@Data
public class MaterialImportRow {
    //物料名称
    @ExcelProperty("物料名称")
    private String materialName;

    //规格型号
    @ExcelProperty("规格型号")
    private String spec;

    //单位
    @ExcelProperty("单位")
    private String unit;

    //所属分类（末级分类全路径，如 金属件 / 五金标准件 / 螺丝）
    @ExcelProperty("所属分类")
    private String categoryPath;

    //关键件（是/否）
    @ExcelProperty("关键件")
    private String keyFlag;

    //默认税率（百分比数字，可带 %）
    @ExcelProperty("默认税率")
    private String taxRate;

    //检验要求（关键件必填）
    @ExcelProperty("检验要求")
    private String inspectRequirement;

    //备注
    @ExcelProperty("备注")
    private String remark;
}
