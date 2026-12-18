package com.fast.srm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.PurchaseRequirement;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 采购申请 Mapper
 */
@Mapper
public interface PurchaseRequirementMapper extends BaseMapper<PurchaseRequirement> {
    /**
     * 分页查询采购申请列表（关联查询采购员姓名与明细条数）
     * @param page 分页对象
     * @param query 查询参数（含数据权限范围 buyerScopeId）
     * @return 分页结果
     */
    Page<PurchaseRequirement> selectRequirementList(@Param("page") Page<PurchaseRequirement> page,
                                                    @Param("query") PurchaseRequirement query);

    /**
     * 根据ID查询采购申请详情（关联查询采购员姓名）
     * @param requirementId 采购申请ID
     * @return 采购申请
     */
    PurchaseRequirement selectRequirementById(@Param("requirementId") Long requirementId);

    /**
     * 查询指定前缀下当日最大申请单号（用于生成流水号）
     * @param prefix 单号前缀，如 PR20261129
     * @return 最大单号，无数据时返回 null
     */
    String selectMaxRequirementNo(@Param("prefix") String prefix);
}
