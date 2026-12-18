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
 * 采购订单明细对象 srm_purchase_order_item
 */
@Data
@TableName("srm_purchase_order_item")
public class PurchaseOrderItem {
    //主键
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    //订单ID，关联 srm_purchase_order.purchase_order_id
    @TableField("order_id")
    private Long orderId;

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

    //数量
    @TableField("quantity")
    private BigDecimal quantity;

    //含税单价
    @TableField("price")
    private BigDecimal price;

    //税率（%）
    @TableField("tax_rate")
    private BigDecimal taxRate;

    //行含税金额（后端计算：数量 × 单价，保留2位）
    @TableField("amount")
    private BigDecimal amount;

    //需求交期
    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField("delivery_date")
    private LocalDate deliveryDate;

    //累计收货数量
    @TableField("received_quantity")
    private BigDecimal receivedQuantity;

    //创建时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date createTime;
}
