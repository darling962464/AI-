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
 * 询价单对象 srm_inquiry
 */
@Data
@TableName("srm_inquiry")
public class Inquiry {
    //主键
    @TableId(value = "inquiry_id", type = IdType.AUTO)
    private Long inquiryId;

    //询价单号（系统生成：RFQ+yyyyMMdd+4位当日流水，不可修改）
    @TableField("inquiry_no")
    private String inquiryNo;

    //询价标题
    @TableField("title")
    private String title;

    //来源采购申请ID
    @TableField("requirement_id")
    private Long requirementId;

    //采购员，关联 user.user_id
    @TableField("buyer_id")
    private Long buyerId;

    //报价截止时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("deadline")
    private Date deadline;

    //付款条件
    @TableField("payment_terms")
    private String paymentTerms;

    //交货要求
    @TableField("delivery_terms")
    private String deliveryTerms;

    //状态：DRAFT 草稿 / QUOTING 报价中 / CLOSED_QUOTE 已截止 / AWARDED 已定标 / FAILED 已流标 / CANCELLED 已关闭
    @TableField("status")
    private String status;

    //邀请不足2家供应商的原因
    @TableField("invite_remark")
    private String inviteRemark;

    //流标原因
    @TableField("fail_reason")
    private String failReason;

    //关闭原因
    @TableField("cancel_reason")
    private String cancelReason;

    //定标报价单ID，关联 srm_quotation.quotation_id
    @TableField("award_quotation_id")
    private Long awardQuotationId;

    //中标供应商ID，关联 srm_supplier.supplier_id
    @TableField("award_supplier_id")
    private Long awardSupplierId;

    //中标供应商编码（快照）
    @TableField("award_supplier_code")
    private String awardSupplierCode;

    //中标供应商名称（快照）
    @TableField("award_supplier_name")
    private String awardSupplierName;

    //中标金额（含税，取中标报价总额）
    @TableField("award_total_amount")
    private BigDecimal awardTotalAmount;

    //定标理由
    @TableField("award_reason")
    private String awardReason;

    //定标时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("award_time")
    private Date awardTime;

    //备注
    @TableField("remark")
    private String remark;

    //创建时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date createTime;

    //询价明细列表（非数据库字段，详情查询返回）
    @TableField(exist = false)
    private List<InquiryItem> items;

    //受邀供应商列表（非数据库字段，邀请供应商整单保存时传入）
    @TableField(exist = false)
    private List<InquirySupplier> suppliers;

    //采购员姓名（非数据库字段，联表查询返回）
    @TableField(exist = false)
    private String buyerName;

    //明细条数（非数据库字段，列表查询返回）
    @TableField(exist = false)
    private Long itemCount;

    //来源申请单号（非数据库字段，详情联表查询返回）
    @TableField(exist = false)
    private String requirementNo;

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
