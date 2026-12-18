package com.fast.srm.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;

/**
 * 询价比价结果对象（非数据库实体，比价查询返回）
 */
@Data
public class QuotationComparison {
    //询价单ID
    private Long inquiryId;

    //询价单号
    private String inquiryNo;

    //询价标题
    private String title;

    //询价状态
    private String status;

    //报价截止时间
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date deadline;

    //价格分权重（%）
    private BigDecimal priceWeight;

    //交期分权重（%）
    private BigDecimal deliveryWeight;

    //供应商比价汇总（按综合得分排序）
    private List<SupplierRow> suppliers;

    //物料比价明细（每个物料一行）
    private List<ItemRow> items;

    /**
     * 供应商比价汇总行
     */
    @Data
    public static class SupplierRow {
        //供应商ID
        private Long supplierId;

        //供应商名称（快照）
        private String supplierName;

        //供应商编码（快照）
        private String supplierCode;

        //报价单号
        private String quotationNo;

        //报价总额（含税）
        private BigDecimal totalAmount;

        //付款条件
        private String paymentTerms;

        //报价有效期
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate validUntil;

        //报价来源：PHONE 电话 / EMAIL 邮件 / ONSITE 现场
        private String quoteSource;

        //已报价行数
        private Integer quotedRows;

        //询价明细总行数
        private Integer totalRows;

        //平均交期（天）
        private BigDecimal avgDeliveryDays;

        //价格分
        private BigDecimal priceScore;

        //交期分
        private BigDecimal deliveryScore;

        //综合得分
        private BigDecimal totalScore;

        //排名（综合得分降序）
        private Integer rank;
    }

    /**
     * 物料比价明细行
     */
    @Data
    public static class ItemRow {
        //询价明细ID
        private Long itemId;

        //物料编码（快照）
        private String materialCode;

        //物料名称（快照）
        private String materialName;

        //规格型号（快照）
        private String spec;

        //单位（快照）
        private String unit;

        //询价数量
        private BigDecimal quantity;

        //本行最低含税单价
        private BigDecimal lowestPrice;

        //本行最低价供应商ID
        private Long lowestSupplierId;

        //本行最快交期（天）
        private Integer fastestDays;

        //本行最快交期供应商ID
        private Long fastestSupplierId;

        //各供应商在本行的报价
        private List<QuoteCell> quotes;
    }

    /**
     * 单个供应商在单个物料上的报价单元格
     */
    @Data
    public static class QuoteCell {
        //供应商ID
        private Long supplierId;

        //含税单价
        private BigDecimal price;

        //税率（%）
        private BigDecimal taxRate;

        //承诺交期（天）
        private Integer deliveryDays;

        //行含税金额
        private BigDecimal amount;

        //备注
        private String remark;

        //是否为本行最低价
        private Boolean lowest;

        //是否为本行最快交期
        private Boolean fastest;
    }
}
