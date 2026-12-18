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
 * 采购价目对象 srm_price_list
 */
@Data
@TableName("srm_price_list")
public class PriceList {
    //主键
    @TableId(value = "price_id", type = IdType.AUTO)
    private Long priceId;

    //供应商ID
    @TableField("supplier_id")
    private Long supplierId;

    //物料ID
    @TableField("material_id")
    private Long materialId;

    //含税单价
    @TableField("price")
    private BigDecimal price;

    //税率（百分比）
    @TableField("tax_rate")
    private BigDecimal taxRate;

    //生效日期
    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField("start_date")
    private LocalDate startDate;

    //失效日期
    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField("end_date")
    private LocalDate endDate;

    //备注
    @TableField("remark")
    private String remark;

    //创建时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date createTime;

    //供应商编码（非数据库字段，联表查询返回）
    @TableField(exist = false)
    private String supplierCode;

    //供应商名称（非数据库字段，联表查询返回）
    @TableField(exist = false)
    private String supplierName;

    //物料编码（非数据库字段，联表查询返回）
    @TableField(exist = false)
    private String materialCode;

    //物料名称（非数据库字段，联表查询返回）
    @TableField(exist = false)
    private String materialName;

    //规格型号（非数据库字段，联表查询返回）
    @TableField(exist = false)
    private String materialSpec;

    //单位（非数据库字段，联表查询返回）
    @TableField(exist = false)
    private String unit;

    //到期状态：未生效/生效中/即将到期/已到期（非数据库字段，列表查询返回）
    @TableField(exist = false)
    private String expireStatus;

    //到期状态筛选参数：未生效/生效中/即将到期/已到期（非数据库字段，仅查询使用）
    @TableField(exist = false)
    private String statusType;

    //查询参数：生效日期下限（含，由 Service 根据 statusType 转换，非数据库字段）
    @TableField(exist = false)
    private LocalDate startDateFrom;

    //查询参数：生效日期上限（含，由 Service 根据 statusType 转换，非数据库字段）
    @TableField(exist = false)
    private LocalDate startDateTo;

    //查询参数：失效日期下限（含，由 Service 根据 statusType 转换，非数据库字段）
    @TableField(exist = false)
    private LocalDate endDateFrom;

    //查询参数：失效日期上限（含，由 Service 根据 statusType 转换，非数据库字段）
    @TableField(exist = false)
    private LocalDate endDateTo;
}
