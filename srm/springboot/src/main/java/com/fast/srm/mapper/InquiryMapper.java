package com.fast.srm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.Inquiry;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 询价单 Mapper
 */
@Mapper
public interface InquiryMapper extends BaseMapper<Inquiry> {
    /**
     * 分页查询询价单列表（关联查询采购员姓名与明细条数）
     * @param page 分页对象
     * @param query 查询参数（含数据权限范围 buyerScopeId）
     * @return 分页结果
     */
    Page<Inquiry> selectInquiryList(@Param("page") Page<Inquiry> page,
                                    @Param("query") Inquiry query);

    /**
     * 根据ID查询询价单详情（关联查询采购员姓名与来源申请单号）
     * @param inquiryId 询价单ID
     * @return 询价单
     */
    Inquiry selectInquiryById(@Param("inquiryId") Long inquiryId);

    /**
     * 查询指定前缀下当日最大询价单号（用于生成流水号）
     * @param prefix 单号前缀，如 RFQ20261129
     * @return 最大单号，无数据时返回 null
     */
    String selectMaxInquiryNo(@Param("prefix") String prefix);
}
