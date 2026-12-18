package com.fast.srm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.PurchaseOrder;
import com.fast.srm.domain.Receipt;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 收货单 Mapper
 */
@Mapper
public interface ReceiptMapper extends BaseMapper<Receipt> {
    /**
     * 分页查询收货单列表（关联查询采购员姓名与明细汇总）
     * @param page 分页对象
     * @param query 查询参数（含数据权限范围 buyerScopeId）
     * @return 分页结果
     */
    Page<Receipt> selectReceiptList(@Param("page") Page<Receipt> page,
                                    @Param("query") Receipt query);

    /**
     * 根据ID查询收货单详情（关联查询采购员姓名）
     * @param receiptId 收货单ID
     * @return 收货单
     */
    Receipt selectReceiptById(@Param("receiptId") Long receiptId);

    /**
     * 查询指定前缀下当日最大收货单号（用于生成流水号）
     * @param prefix 单号前缀，如 GR20261130
     * @return 最大单号，无数据时返回 null
     */
    String selectMaxReceiptNo(@Param("prefix") String prefix);

    /**
     * 查询可收货订单列表（已审批未完结，且存在未收齐明细）
     * @param buyerScopeId 数据权限筛选参数，非管理员传当前用户ID
     * @return 订单列表
     */
    List<PurchaseOrder> selectReceivableOrderList(@Param("buyerScopeId") Long buyerScopeId);
}
