package com.fast.srm.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.Inquiry;
import com.fast.srm.domain.InquirySupplier;

import java.util.List;

/**
 * 询价单 Service 接口
 */
public interface IInquiryService {
    /**
     * 分页查询询价单列表（非管理员只返回本人负责的数据）
     * @param page 分页对象
     * @param query 查询参数
     * @return 分页结果
     */
    Page<Inquiry> selectInquiryList(Page<Inquiry> page, Inquiry query);

    /**
     * 根据ID查询询价单详情（含明细）
     * @param inquiryId 询价单ID
     * @return 询价单
     */
    Inquiry selectInquiryById(Long inquiryId);

    /**
     * 新增询价单（系统生成单号，固定为草稿状态）
     * @param inquiry 询价单（含明细）
     * @return 影响行数
     */
    int insertInquiry(Inquiry inquiry);

    /**
     * 修改询价单（仅草稿，明细覆盖式重建）
     * @param inquiry 询价单（含明细）
     * @return 影响行数
     */
    int updateInquiry(Inquiry inquiry);

    /**
     * 删除询价单（仅草稿，物理删除主表、明细与邀请记录）
     * @param inquiryIds 询价单ID数组
     * @return 影响行数
     */
    int deleteInquiryByIds(Long[] inquiryIds);

    /**
     * 查询询价单的受邀供应商列表
     * @param inquiryId 询价单ID
     * @return 受邀供应商列表
     */
    List<InquirySupplier> selectInquirySupplierList(Long inquiryId);

    /**
     * 邀请供应商整单保存（仅草稿，覆盖式重建邀请名单）
     * @param inquiry 询价单（含受邀供应商列表与不足2家原因）
     * @return 影响行数
     */
    int saveInquirySuppliers(Inquiry inquiry);

    /**
     * 发布询价单（仅草稿，发布后进入报价中）
     * @param inquiryId 询价单ID
     * @return 影响行数
     */
    int publishInquiry(Long inquiryId);

    /**
     * 截止报价（仅报价中，截止后报价录入锁定）
     * @param inquiryId 询价单ID
     * @return 影响行数
     */
    int closeQuote(Long inquiryId);

    /**
     * 流标（仅已截止，须填写流标原因）
     * @param inquiry 询价单（含ID与流标原因）
     * @return 影响行数
     */
    int failInquiry(Inquiry inquiry);

    /**
     * 关闭询价单（仅草稿/报价中，须填写关闭原因）
     * @param inquiry 询价单（含ID与关闭原因）
     * @return 影响行数
     */
    int cancelInquiry(Inquiry inquiry);

    /**
     * 定标（仅已截止，整单选定一家中标供应商，须填写定标理由）
     * @param inquiry 询价单（含ID、中标供应商ID与定标理由）
     * @return 影响行数
     */
    int awardInquiry(Inquiry inquiry);

    /**
     * 采购申请转询价（生成询价草稿并回写已转询价数量）
     * @param inquiry 询价单（含来源申请ID与明细）
     * @return 影响行数
     */
    int convertInquiry(Inquiry inquiry);
}
