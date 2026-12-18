package com.fast.srm.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

/**
 * 采购订单对象 srm_purchase_order
 */
@Data
@TableName("srm_purchase_order")
public class PurchaseOrder {
    //主键
    @TableId(value = "purchase_order_id", type = IdType.AUTO)
    private Long purchaseOrderId;

    //订单号（系统生成：PO+yyyyMMdd+4位当日流水，不可修改）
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

    //关联合同ID，关联 srm_contract.contract_id
    @TableField("contract_id")
    private Long contractId;

    //合同单号（快照）
    @TableField("contract_no")
    private String contractNo;

    //来源询价单ID，关联 srm_inquiry.inquiry_id
    @TableField("source_inquiry_id")
    private Long sourceInquiryId;

    //来源询价单号（快照）
    @TableField("source_inquiry_no")
    private String sourceInquiryNo;

    //交货地址
    @TableField("delivery_address")
    private String deliveryAddress;

    //付款条件
    @TableField("payment_terms")
    private String paymentTerms;

    //订单含税总金额
    @TableField("amount")
    private BigDecimal amount;

    //状态：DRAFT 草稿 / PENDING_AUDIT 待审批 / APPROVED 待发货 / PARTIAL 部分到货 / COMPLETED 已完成 / CLOSED 已关闭 / CANCELLED 已取消
    @TableField("status")
    private String status;

    //审批状态：0 待审批 / 1 通过 / 2 驳回
    @TableField("audit_status")
    private Integer auditStatus;

    //审批人，关联 user.user_id
    @TableField("audit_by")
    private Long auditBy;

    //审批时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("audit_time")
    private Date auditTime;

    //审批意见
    @TableField("audit_remark")
    private String auditRemark;

    //关闭原因
    @TableField("close_reason")
    private String closeReason;

    //备注
    @TableField("remark")
    private String remark;

    //创建时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date createTime;

    //订单明细列表（非数据库字段，详情查询返回）
    @TableField(exist = false)
    private List<PurchaseOrderItem> items;

    //采购员姓名（非数据库字段，联表查询返回）
    @TableField(exist = false)
    private String buyerName;

    //审批人姓名（非数据库字段，详情联表查询返回）
    @TableField(exist = false)
    private String auditByName;

    //数据权限筛选参数：非管理员只能查看本人数据（非数据库字段，仅查询使用）
    @TableField(exist = false)
    private Long buyerScopeId;

    //查询参数：创建时间起（yyyy-MM-dd，非数据库字段，仅查询使用）
    @TableField(exist = false)
    private String createTimeFrom;

    //查询参数：创建时间止（yyyy-MM-dd，非数据库字段，仅查询使用）
    @TableField(exist = false)
    private String createTimeTo;
}
