package com.fast.srm.service;

import com.fast.srm.domain.Quotation;
import com.fast.srm.domain.QuotationComparison;

import java.util.List;

/**
 * 供应商报价单 Service 接口
 */
public interface IQuotationService {
    /**
     * 查询询价单下的报价列表（含明细）
     * @param inquiryId 询价单ID
     * @return 报价列表
     */
    List<Quotation> selectQuotationList(Long inquiryId);

    /**
     * 保存报价（新增或覆盖更新，仅报价中且未截止）
     * @param quotation 报价单（含明细）
     * @return 影响行数
     */
    int saveQuotation(Quotation quotation);

    /**
     * 询价比价：物料横向对比各供应商报价，标识最低价/最快交期并计算综合得分排名
     * @param inquiryId 询价单ID
     * @return 比价结果
     */
    QuotationComparison selectComparison(Long inquiryId);
}
