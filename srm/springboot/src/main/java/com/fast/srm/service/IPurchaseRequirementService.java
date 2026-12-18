package com.fast.srm.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.PurchaseRequirement;

/**
 * 采购申请 Service 接口
 */
public interface IPurchaseRequirementService {
    /**
     * 分页查询采购申请列表（非管理员只返回本人负责的数据）
     * @param page 分页对象
     * @param query 查询参数
     * @return 分页结果
     */
    Page<PurchaseRequirement> selectRequirementList(Page<PurchaseRequirement> page, PurchaseRequirement query);

    /**
     * 根据ID查询采购申请详情（含明细）
     * @param requirementId 采购申请ID
     * @return 采购申请
     */
    PurchaseRequirement selectRequirementById(Long requirementId);

    /**
     * 新增采购申请（系统生成单号，金额由后端计算）
     * @param requirement 采购申请（含明细）
     * @return 影响行数
     */
    int insertRequirement(PurchaseRequirement requirement);

    /**
     * 修改采购申请（仅草稿，明细覆盖式重建）
     * @param requirement 采购申请（含明细）
     * @return 影响行数
     */
    int updateRequirement(PurchaseRequirement requirement);

    /**
     * 删除采购申请（仅草稿，物理删除主表与明细）
     * @param requirementIds 采购申请ID数组
     * @return 影响行数
     */
    int deleteRequirementByIds(Long[] requirementIds);

    /**
     * 提交审批（仅草稿，状态置为待审批并清空历史审批记录）
     * @param requirementId 采购申请ID
     * @return 影响行数
     */
    int submitRequirement(Long requirementId);

    /**
     * 审批采购申请（仅管理员，单级审批：通过或驳回）
     * @param requirement 审批参数（requirementId、auditStatus、auditRemark）
     * @return 影响行数
     */
    int auditRequirement(PurchaseRequirement requirement);
}
