package com.fast.srm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.Contract;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 采购合同 Mapper
 */
@Mapper
public interface ContractMapper extends BaseMapper<Contract> {
    /**
     * 分页查询合同列表（关联查询采购员姓名）
     * @param page 分页对象
     * @param query 查询参数（含数据权限范围 buyerScopeId）
     * @return 分页结果
     */
    Page<Contract> selectContractList(@Param("page") Page<Contract> page,
                                      @Param("query") Contract query);

    /**
     * 根据ID查询合同详情（关联查询采购员与审批人姓名）
     * @param contractId 合同ID
     * @return 采购合同
     */
    Contract selectContractById(@Param("contractId") Long contractId);

    /**
     * 查询指定前缀下当日最大合同单号（用于生成流水号）
     * @param prefix 单号前缀，如 CT20261130
     * @return 最大单号，无数据时返回 null
     */
    String selectMaxContractNo(@Param("prefix") String prefix);
}
