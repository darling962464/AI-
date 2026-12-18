package com.fast.srm.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * 读取 SRM 比价相关配置
 *
 * 对应 application.yml 中以 srm.comparison 开头的配置项
 */
@Data
@Component
@ConfigurationProperties(prefix = "srm.comparison")
public class ComparisonConfig {

    //价格分权重（%），默认 70
    private BigDecimal priceWeight = new BigDecimal("70");

    //交期分权重（%），默认 30
    private BigDecimal deliveryWeight = new BigDecimal("30");
}
