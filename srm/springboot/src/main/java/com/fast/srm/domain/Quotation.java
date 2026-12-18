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
 * 供应商报价单对象 srm_quotation
 */
@Data
@TableName("srm_quotation")
public class Quotation {
    //主键
    @TableId(value = "quotation_id", type = IdType.AUTO)
    private Long quotationId;

    //报价单号（系统生成：QT+yyyyMMdd+4位当日流水，不可修改）
    @TableField("quotation_no")
    private String quotationNo;

    //询价单ID，关联 srm_inquiry.inquiry_id
    @TableField("inquiry_id")
    private Long inquiryId;

    //供应商ID，关联 srm_supplier.supplier_id
    @TableField("supplier_id")
    private Long supplierId;

    //供应商编码（快照）
    @TableField("supplier_code")
    private String supplierCode;

    //供应商名称（快照）
    @TableField("supplier_name")
    private String supplierName;

    //报价来源：PHONE 电话 / EMAIL 邮件 / ONSITE 现场
    @TableField("quote_source")
    private String quoteSource;

    //付款条件
    @TableField("payment_terms")
    private String paymentTerms;

    //报价有效期
    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField("valid_until")
    private LocalDate validUntil;

    //报价总额（含税，后端计算）
    @TableField("total_amount")
    private BigDecimal totalAmount;

    //备注
    @TableField("remark")
    private String remark;

    //代录人，关联 user.user_id
    @TableField("create_by")
    private Long createBy;

    //创建时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date createTime;

    //报价明细列表（非数据库字段，查询与保存时使用）
    @TableField(exist = false)
    private List<QuotationItem> items;
}
