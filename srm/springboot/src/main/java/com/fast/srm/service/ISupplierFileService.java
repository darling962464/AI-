package com.fast.srm.service;

import com.fast.srm.domain.SupplierFile;

import java.util.List;

/**
 * 供应商附件 service接口
 */
public interface ISupplierFileService {
    /**
     * 查询指定供应商的附件列表
     * @param supplierId 供应商ID
     * @return 附件列表
     */
    List<SupplierFile> selectFileList(Long supplierId);

    /**
     * 新增供应商附件
     * @param file 附件信息
     * @return 影响行数
     */
    int insertFile(SupplierFile file);

    /**
     * 删除供应商附件（删除记录，磁盘文件保留）
     * @param fileIds 附件ID数组
     * @return 影响行数
     */
    int deleteFileByIds(Long[] fileIds);
}
