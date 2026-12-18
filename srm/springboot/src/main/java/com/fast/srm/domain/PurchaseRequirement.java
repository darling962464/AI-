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
 * 采购申请对象 srm_purchase_requirement
 */
@Data
@TableName("srm_purchase_requirement")
public class PurchaseRequirement {
    //主键
    @TableId(value = "requirement_id", type = IdType.AUTO)
    private Long requirementId;

    //申请单号（系统生成：PR+yyyyMMdd+4位当日流水，不可修改）
    @TableField("requirement_no")
    private String requirementNo;

    //申请部门
    @TableField("apply_dept")
    private String applyDept;

    //采购员，关联 user.user_id
    @TableField("buyer_id")
    private Long buyerId;

    //预估总金额（行金额汇总，后端计算）
    @TableField("total_amount")
    private BigDecimal totalAmount;

    //状态：DRAFT 草稿 / PENDING 待审批 / APPROVED 已通过 / CONVERTED 已转询价（后续功能使用）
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

    //备注
    @TableField("remark")
    private String remark;

    //创建时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date createTime;

    //申请明细列表（非数据库字段，详情查询返回）
    @TableField(exist = false)
    private List<PurchaseRequirementItem> items;

    //采购员姓名（非数据库字段，联表查询返回）
    @TableField(exist = false)
    private String buyerName;

    //审批人姓名（非数据库字段，详情联表查询返回）
    @TableField(exist = false)
    private String auditByName;

    //明细条数（非数据库字段，列表查询返回）
    @TableField(exist = false)
    private Long itemCount;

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
