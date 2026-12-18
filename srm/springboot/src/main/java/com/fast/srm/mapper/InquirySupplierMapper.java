package com.fast.srm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fast.srm.domain.InquirySupplier;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 询价邀请供应商 Mapper
 */
@Mapper
public interface InquirySupplierMapper extends BaseMapper<InquirySupplier> {
    /**
     * 查询询价单的受邀供应商列表（关联查询供应商分级与状态）
     * @param inquiryId 询价单ID
     * @return 受邀供应商列表
     */
    List<InquirySupplier> selectByInquiryId(@Param("inquiryId") Long inquiryId);
}
