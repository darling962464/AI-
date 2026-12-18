package com.fast.srm.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.util.Date;

/**
 * 询价邀请供应商对象 srm_inquiry_supplier
 */
@Data
@TableName("srm_inquiry_supplier")
public class InquirySupplier {
    //主键
    @TableId(value = "invite_id", type = IdType.AUTO)
    private Long inviteId;

    //询价单ID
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

    //是否已报价：0 未报价 / 1 已报价（报价代录功能使用）
    @TableField("quoted")
    private Integer quoted;

    //创建时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date createTime;

    //供应商分级（非数据库字段，联表 srm_supplier 查询返回）
    @TableField(exist = false)
    private String supplierLevel;

    //供应商状态（非数据库字段，联表 srm_supplier 查询返回）
    @TableField(exist = false)
    private String supplierStatus;
}
