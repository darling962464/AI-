package com.fast.srm.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.Contract;

/**
 * 采购合同 Service 接口
 */
public interface IContractService {
    /**
     * 分页查询合同列表（非管理员只返回本人负责的数据）
     * @param page 分页对象
     * @param query 查询参数
     * @return 分页结果
     */
    Page<Contract> selectContractList(Page<Contract> page, Contract query);

    /**
     * 根据ID查询合同详情
     * @param contractId 合同ID
     * @return 采购合同
     */
    Contract selectContractById(Long contractId);

    /**
     * 新增合同（系统生成单号，固定为草稿状态）
     * @param contract 采购合同
     * @return 影响行数
     */
    int insertContract(Contract contract);

    /**
     * 修改合同（仅草稿可改）
     * @param contract 采购合同
     * @return 影响行数
     */
    int updateContract(Contract contract);

    /**
     * 删除合同（仅草稿，物理删除）
     * @param contractIds 合同ID数组
     * @return 影响行数
     */
    int deleteContractByIds(Long[] contractIds);

    /**
     * 由定标结果生成合同草稿（带出中标供应商与中标金额，同一询价单仅生成一次）
     * @param contract 采购合同（含来源询价单ID）
     * @return 生成的采购合同
     */
    Contract convertContract(Contract contract);

    /**
     * 提交合同审批（仅草稿，提交后状态置审批中）
     * @param contractId 合同ID
     * @return 影响行数
     */
    int submitContract(Long contractId);

    /**
     * 审批合同（通过置待签署，驳回退回草稿）
     * @param contract 采购合同（含合同ID、审批结果、审批意见）
     * @return 影响行数
     */
    int auditContract(Contract contract);

    /**
     * 登记合同签署（仅待签署状态，登记后置为已生效）
     * @param contract 采购合同（含合同ID、签署日期、生效日期）
     * @return 影响行数
     */
    int registerSign(Contract contract);

    /**
     * 终止合同（仅已生效状态，终止原因必填）
     * @param contract 采购合同（含合同ID、终止原因）
     * @return 影响行数
     */
    int terminateContract(Contract contract);

    /**
     * 作废合同（仅草稿状态，作废原因必填，原因存入 terminate_reason）
     * @param contract 采购合同（含合同ID、作废原因）
     * @return 影响行数
     */
    int cancelContract(Contract contract);
}
