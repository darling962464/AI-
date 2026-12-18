package com.fast.srm.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.util.Date;

/**
 * 供应商档案对象 srm_supplier
 */
@Data
@TableName("srm_supplier")
public class Supplier {
    //主键
    @TableId(value = "supplier_id", type = IdType.AUTO)
    private Long supplierId;

    //供应商编码（系统生成，不可修改）
    @TableField("supplier_code")
    private String supplierCode;

    //供应商全称
    @TableField("supplier_name")
    private String supplierName;

    //分级：STRATEGIC/CORE/GENERAL/BACKUP
    @TableField("supplier_level")
    private String supplierLevel;

    //状态：QUALIFIED/SUSPENDED/ELIMINATED/BLACKLIST
    @TableField("supplier_status")
    private String supplierStatus;

    //详细地址
    private String address;

    //主联系人
    @TableField("contact_name")
    private String contactName;

    //联系电话
    @TableField("contact_phone")
    private String contactPhone;

    //开户行
    @TableField("bank_name")
    private String bankName;

    //银行账号
    @TableField("bank_account")
    private String bankAccount;

    //账户名称
    @TableField("account_name")
    private String accountName;

    //负责采购员，关联 user.user_id
    @TableField("buyer_id")
    private Long buyerId;

    //来源：DEVELOP/REFER/OTHER
    @TableField("source_type")
    private String sourceType;

    //标签，逗号分隔
    private String tags;

    //备注
    private String remark;

    //创建时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date createTime;

    //负责采购员姓名（关联查询字段，不属于 srm_supplier 表）
    @TableField(exist = false)
    private String buyerName;
}
