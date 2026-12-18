package com.fast.srm.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.util.Date;

/**
 * 物料分类对象 srm_material_category
 */
@Data
@TableName("srm_material_category")
public class MaterialCategory {
    //主键
    @TableId(value = "material_category_id", type = IdType.AUTO)
    private Long materialCategoryId;

    //上级分类，0 表示根
    @TableField("parent_id")
    private Long parentId;

    //分类名称
    @TableField("category_name")
    private String categoryName;

    //层级：1/2/3
    @TableField("category_level")
    private Integer categoryLevel;

    //排序，同级升序
    @TableField("sort")
    private Integer sort;

    //状态：ENABLE 启用 / DISABLE 停用
    @TableField("status")
    private String status;

    //创建时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date createTime;

    //更新时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("update_time")
    private Date updateTime;
}
