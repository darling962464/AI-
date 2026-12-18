package com.fast.srm.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.util.Date;

/**
 * 供应商附件对象 srm_supplier_file
 */
@Data
@TableName("srm_supplier_file")
public class SupplierFile {
    //主键
    @TableId(value = "file_id", type = IdType.AUTO)
    private Long fileId;

    //供应商ID
    @TableField("supplier_id")
    private Long supplierId;

    //原始文件名
    @TableField("file_name")
    private String fileName;

    //访问地址，/profile/upload/xxx
    @TableField("file_url")
    private String fileUrl;

    //文件大小（字节）
    @TableField("file_size")
    private Long fileSize;

    //文件类型（扩展名）
    @TableField("file_type")
    private String fileType;

    //上传时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date createTime;
}
