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
 * 收货明细对象 srm_receipt_item
 */
@Data
@TableName("srm_receipt_item")
public class ReceiptItem {
    //主键
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    //收货单ID，关联 srm_receipt.receipt_id
    @TableField("receipt_id")
    private Long receiptId;

    //订单明细ID，关联 srm_purchase_order_item.id
    @TableField("order_item_id")
    private Long orderItemId;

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

    //含税单价（订单快照）
    @TableField("price")
    private BigDecimal price;

    //税率（%）
    @TableField("tax_rate")
    private BigDecimal taxRate;

    //本次实收数量
    @TableField("quantity")
    private BigDecimal quantity;

    //行含税金额（后端计算：数量 × 单价，保留2位）
    @TableField("amount")
    private BigDecimal amount;

    //批次号
    @TableField("batch_no")
    private String batchNo;

    //累计已退数量
    @TableField("returned_quantity")
    private BigDecimal returnedQuantity;

    //创建时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date createTime;
}
