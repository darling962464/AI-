package com.fast.srm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fast.srm.domain.SupplierFile;
import com.fast.srm.mapper.SupplierFileMapper;
import com.fast.srm.mapper.SupplierMapper;
import com.fast.srm.service.ISupplierFileService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

/**
 * 供应商附件 service实现方法
 */
@Service
public class SupplierFileServiceImpl implements ISupplierFileService {
    @Resource
    private SupplierFileMapper supplierFileMapper;

    @Resource
    private SupplierMapper supplierMapper;

    /**
     * 查询指定供应商的附件列表
     * @param supplierId 供应商ID
     * @return 附件列表
     */
    @Override
    public List<SupplierFile> selectFileList(Long supplierId) {
        LambdaQueryWrapper<SupplierFile> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SupplierFile::getSupplierId, supplierId).orderByDesc(SupplierFile::getFileId);
        return supplierFileMapper.selectList(wrapper);
    }

    /**
     * 新增供应商附件
     * @param file 附件信息
     * @return 影响行数
     */
    @Override
    public int insertFile(SupplierFile file) {
        if (file.getSupplierId() == null) {
            throw new RuntimeException("供应商ID不能为空");
        }
        if (supplierMapper.selectById(file.getSupplierId()) == null) {
            throw new RuntimeException("供应商不存在");
        }
        return supplierFileMapper.insert(file);
    }

    /**
     * 删除供应商附件（删除记录，磁盘文件保留）
     * @param fileIds 附件ID数组
     * @return 影响行数
     */
    @Override
    public int deleteFileByIds(Long[] fileIds) {
        if (fileIds == null || fileIds.length == 0) {
            return 0;
        }
        return supplierFileMapper.deleteBatchIds(Arrays.asList(fileIds));
    }
}
