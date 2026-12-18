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
import java.util.List;

/**
 * 收货单对象 srm_receipt
 */
@Data
@TableName("srm_receipt")
public class Receipt {
    //主键
    @TableId(value = "receipt_id", type = IdType.AUTO)
    private Long receiptId;

    //收货单号（系统生成：GR+yyyyMMdd+4位当日流水，不可修改）
    @TableField("receipt_no")
    private String receiptNo;

    //采购订单ID，关联 srm_purchase_order.purchase_order_id
    @TableField("order_id")
    private Long orderId;

    //订单号（快照）
    @TableField("order_no")
    private String orderNo;

    //供应商ID，关联 srm_supplier.supplier_id
    @TableField("supplier_id")
    private Long supplierId;

    //供应商编码（快照）
    @TableField("supplier_code")
    private String supplierCode;

    //供应商名称（快照）
    @TableField("supplier_name")
    private String supplierName;

    //负责采购员，关联 user.user_id
    @TableField("buyer_id")
    private Long buyerId;

    //送货单号
    @TableField("delivery_no")
    private String deliveryNo;

    //到货日期
    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField("receive_date")
    private LocalDate receiveDate;

    //备注
    @TableField("remark")
    private String remark;

    //创建时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date createTime;

    //收货明细列表（非数据库字段，详情查询返回）
    @TableField(exist = false)
    private List<ReceiptItem> items;

    //采购员姓名（非数据库字段，联表查询返回）
    @TableField(exist = false)
    private String buyerName;

    //收货行数（非数据库字段，列表查询返回）
    @TableField(exist = false)
    private Integer itemCount;

    //收货总数量（非数据库字段，列表查询返回）
    @TableField(exist = false)
    private BigDecimal totalQuantity;

    //数据权限筛选参数：非管理员只能查看本人数据（非数据库字段，仅查询使用）
    @TableField(exist = false)
    private Long buyerScopeId;

    //查询参数：到货日期起（yyyy-MM-dd，非数据库字段，仅查询使用）
    @TableField(exist = false)
    private String receiveDateFrom;

    //查询参数：到货日期止（yyyy-MM-dd，非数据库字段，仅查询使用）
    @TableField(exist = false)
    private String receiveDateTo;
}
