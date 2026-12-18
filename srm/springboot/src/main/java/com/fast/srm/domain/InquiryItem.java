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
 * 询价明细对象 srm_inquiry_item
 */
@Data
@TableName("srm_inquiry_item")
public class InquiryItem {
    //主键
    @TableId(value = "item_id", type = IdType.AUTO)
    private Long itemId;

    //询价单ID
    @TableField("inquiry_id")
    private Long inquiryId;

    //来源采购申请明细ID
    @TableField("requirement_item_id")
    private Long requirementItemId;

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

    //询价数量
    @TableField("quantity")
    private BigDecimal quantity;

    //需求日期
    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField("demand_date")
    private LocalDate demandDate;

    //备注
    @TableField("remark")
    private String remark;

    //创建时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date createTime;
}
