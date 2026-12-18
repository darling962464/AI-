package com.fast.srm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fast.srm.domain.Quotation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 供应商报价单 Mapper
 */
@Mapper
public interface QuotationMapper extends BaseMapper<Quotation> {
    /**
     * 查询指定前缀下当日最大报价单号（用于生成流水号）
     * @param prefix 单号前缀，如 QT20261129
     * @return 最大单号，无数据时返回 null
     */
    String selectMaxQuotationNo(@Param("prefix") String prefix);
}
