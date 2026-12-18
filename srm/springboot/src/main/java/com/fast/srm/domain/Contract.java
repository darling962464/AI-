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
 * 采购合同对象 srm_contract
 */
@Data
@TableName("srm_contract")
public class Contract {
    //主键
    @TableId(value = "contract_id", type = IdType.AUTO)
    private Long contractId;

    //合同单号（系统生成：CT+yyyyMMdd+4位当日流水，不可修改）
    @TableField("contract_no")
    private String contractNo;

    //合同名称
    @TableField("contract_name")
    private String contractName;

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

    //来源询价单ID，关联 srm_inquiry.inquiry_id
    @TableField("source_inquiry_id")
    private Long sourceInquiryId;

    //来源询价单号（快照）
    @TableField("source_inquiry_no")
    private String sourceInquiryNo;

    //合同含税总金额
    @TableField("amount")
    private BigDecimal amount;

    //付款条款
    @TableField("payment_terms")
    private String paymentTerms;

    //生效日期
    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField("effective_date")
    private Date effectiveDate;

    //到期日期
    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField("expire_date")
    private Date expireDate;

    //签署日期
    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField("sign_date")
    private Date signDate;

    //合同文本路径
    @TableField("contract_file")
    private String contractFile;

    //状态：DRAFT 草稿 / PENDING 审批中 / SIGNING 待签署 / EFFECTIVE 已生效 / TERMINATED 已终止 / CANCELLED 已作废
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

    //终止原因
    @TableField("terminate_reason")
    private String terminateReason;

    //备注
    @TableField("remark")
    private String remark;

    //创建时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date createTime;

    //采购员姓名（非数据库字段，联表查询返回）
    @TableField(exist = false)
    private String buyerName;

    //审批人姓名（非数据库字段，详情联表查询返回）
    @TableField(exist = false)
    private String auditByName;

    //数据权限筛选参数：非管理员只能查看本人数据（非数据库字段，仅查询使用）
    @TableField(exist = false)
    private Long buyerScopeId;

    //查询参数：到期日期起（yyyy-MM-dd，非数据库字段，仅查询使用）
    @TableField(exist = false)
    private String expireDateFrom;

    //查询参数：到期日期止（yyyy-MM-dd，非数据库字段，仅查询使用）
    @TableField(exist = false)
    private String expireDateTo;

    //生成合同草稿的询价单ID（非数据库字段，仅生成接口入参使用）
    @TableField(exist = false)
    private Long inquiryId;
}
