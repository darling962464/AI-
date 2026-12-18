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
 * 供应商报价明细对象 srm_quotation_item
 */
@Data
@TableName("srm_quotation_item")
public class QuotationItem {
    //主键
    @TableId(value = "quotation_item_id", type = IdType.AUTO)
    private Long quotationItemId;

    //报价单ID，关联 srm_quotation.quotation_id
    @TableField("quotation_id")
    private Long quotationId;

    //询价明细ID，关联 srm_inquiry_item.item_id
    @TableField("inquiry_item_id")
    private Long inquiryItemId;

    //物料ID，关联 srm_material.material_id
    @TableField("material_id")
    private Long materialId;

    //物料编码（快照）
    @TableField("material_code")
    private String materialCode;

    //物料名称（快照）
    @TableField("material_name")
    private String materialName;

    //规格型号（快照）
    @TableField("spec")
    private String spec;

    //单位（快照）
    @TableField("unit")
    private String unit;

    //含税单价
    @TableField("price")
    private BigDecimal price;

    //税率（%）
    @TableField("tax_rate")
    private BigDecimal taxRate;

    //承诺交期（天）
    @TableField("delivery_days")
    private Integer deliveryDays;

    //行含税金额（后端计算：数量 × 含税单价，保留2位）
    @TableField("amount")
    private BigDecimal amount;

    //备注
    @TableField("remark")
    private String remark;

    //创建时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date createTime;
}
