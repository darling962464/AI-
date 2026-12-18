package com.fast.srm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.PriceList;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 采购价目 Mapper
 */
@Mapper
public interface PriceListMapper extends BaseMapper<PriceList> {
    /**
     * 分页查询价目列表（关联查询供应商与物料信息，派生到期状态）
     * @param page 分页对象
     * @param query 查询参数
     * @return 分页结果
     */
    Page<PriceList> selectPriceListList(@Param("page") Page<PriceList> page, @Param("query") PriceList query);
}
