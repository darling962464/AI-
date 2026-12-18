package com.fast.srm.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;

/**
 * 采购申请明细对象 srm_purchase_requirement_item
 */
@Data
@TableName("srm_purchase_requirement_item")
public class PurchaseRequirementItem {
    //主键
    @TableId(value = "item_id", type = IdType.AUTO)
    private Long itemId;

    //采购申请ID
    @TableField("requirement_id")
    private Long requirementId;

    //物料ID，关联 srm_material.material_id
    @TableField("material_id")
    private Long materialId;

    //物料编码（下单时快照）
    @TableField("material_code")
    private String materialCode;

    //物料名称（下单时快照）
    @TableField("material_name")
    private String materialName;

    //规格型号（下单时快照）
    @TableField("spec")
    private String spec;

    //单位（下单时快照）
    @TableField("unit")
    private String unit;

    //申请数量
    @TableField("quantity")
    private BigDecimal quantity;

    //已转询价/下单数量（后续 使用）
    @TableField("converted_quantity")
    private BigDecimal convertedQuantity;

    //需求日期
    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField("demand_date")
    private LocalDate demandDate;

    //预估含税单价
    @TableField("est_price")
    private BigDecimal estPrice;

    //行金额（数量×预估单价，后端计算）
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
