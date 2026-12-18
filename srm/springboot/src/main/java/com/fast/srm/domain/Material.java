package com.fast.srm.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 物料档案对象 srm_material
 */
@Data
@TableName("srm_material")
public class Material {
    //主键
    @TableId(value = "material_id", type = IdType.AUTO)
    private Long materialId;

    //物料编码（系统生成：MAT+短UUID（8位），不可修改）
    @TableField("material_code")
    private String materialCode;

    //物料名称
    @TableField("material_name")
    private String materialName;

    //规格型号
    @TableField("spec")
    private String spec;

    //单位
    @TableField("unit")
    private String unit;

    //物料分类，关联 srm_material_category.material_category_id
    @TableField("category_id")
    private Long categoryId;

    //是否关键件：1 是 / 0 否
    @TableField("is_key_material")
    private Integer isKeyMaterial;

    //默认税率（百分比）
    @TableField("default_tax_rate")
    private BigDecimal defaultTaxRate;

    //检验要求，关键件必填
    @TableField("inspect_requirement")
    private String inspectRequirement;

    //备注
    @TableField("remark")
    private String remark;

    //创建时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date createTime;

    //分类名称（非数据库字段，由 Service 填充）
    @TableField(exist = false)
    private String categoryName;

    //分类全路径（非数据库字段，由 Service 填充）
    @TableField(exist = false)
    private String categoryPath;
}
