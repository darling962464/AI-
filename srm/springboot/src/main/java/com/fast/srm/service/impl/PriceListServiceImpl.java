package com.fast.srm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.Material;
import com.fast.srm.domain.PriceList;
import com.fast.srm.domain.Supplier;
import com.fast.srm.mapper.MaterialMapper;
import com.fast.srm.mapper.PriceListMapper;
import com.fast.srm.mapper.SupplierMapper;
import com.fast.srm.service.IPriceListService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;

/**
 * 采购价目 service实现
 *
 * 关键业务规则：
 * 1. 只有合格（QUALIFIED）状态的供应商才能维护价目；
 * 2. 同供应商同物料的价目有效期不允许重叠（编辑时排除自身）；
 * 3. 税率未传时默认带出物料档案的默认税率；
 * 4. 编辑不允许变更供应商与物料归属，删除为物理删除。
 */
@Service
public class PriceListServiceImpl implements IPriceListService {
    //价目表 Mapper
    @Resource
    private PriceListMapper priceListMapper;

    //供应商 Mapper（校验供应商存在且为合格状态）
    @Resource
    private SupplierMapper supplierMapper;

    //物料 Mapper（校验物料存在并取默认税率）
    @Resource
    private MaterialMapper materialMapper;

    /**
     * 分页查询价目列表
     * @param page 分页对象
     * @param query 查询参数（含到期状态筛选 statusType）
     * @return 分页结果（每行补充 expireStatus）
     */
    @Override
    public Page<PriceList> selectPriceListList(Page<PriceList> page, PriceList query) {
        //以今天为基准日，只取一次，避免循环内重复读取系统时间
        LocalDate today = LocalDate.now();
        //把到期状态筛选翻译成日期范围条件：XML 只做 null 判断与日期比较，状态逻辑集中在本方法
        if ("未生效".equals(query.getStatusType())) {
            //未生效：生效日期在明天及以后
            query.setStartDateFrom(today.plusDays(1));
        } else if ("已到期".equals(query.getStatusType())) {
            //已到期：失效日期在昨天及以前
            query.setEndDateTo(today.minusDays(1));
        } else if ("即将到期".equals(query.getStatusType())) {
            //即将到期：已生效（生效日不晚于今天）且 30 天内失效
            query.setStartDateTo(today);
            query.setEndDateFrom(today);
            query.setEndDateTo(today.plusDays(30));
        } else if ("生效中".equals(query.getStatusType())) {
            //生效中：已生效且失效日期在 31 天及以后
            query.setStartDateTo(today);
            query.setEndDateFrom(today.plusDays(31));
        }
        //执行联表分页查询（供应商编码/名称、物料编码/名称/规格/单位由 XML 一并查出）
        Page<PriceList> result = priceListMapper.selectPriceListList(page, query);
        //到期预警线：失效日期在 30 天以内视为“即将到期”
        LocalDate warningLine = today.plusDays(30);
        //逐行计算到期状态，判断顺序与上方筛选口径保持一致
        for (PriceList item : result.getRecords()) {
            if (item.getStartDate() != null && item.getStartDate().isAfter(today)) {
                //生效日期还没到：未生效
                item.setExpireStatus("未生效");
            } else if (item.getEndDate() != null && item.getEndDate().isBefore(today)) {
                //失效日期已过：已到期
                item.setExpireStatus("已到期");
            } else if (item.getEndDate() != null && !item.getEndDate().isAfter(warningLine)) {
                //失效日期在 30 天内：即将到期
                item.setExpireStatus("即将到期");
            } else {
                //已生效且距离失效超过 30 天：生效中
                item.setExpireStatus("生效中");
            }
        }
        return result;
    }

    /**
     * 根据ID查询价目详情
     * @param priceId 价目ID
     * @return 价目信息
     */
    @Override
    public PriceList selectPriceListById(Long priceId) {
        //主键查询，用于编辑弹窗回填
        return priceListMapper.selectById(priceId);
    }

    /**
     * 新增价目
     * @param priceList 价目信息
     * @return 影响行数
     */
    @Override
    public int insertPriceList(PriceList priceList) {
        //供应商必选
        if (priceList.getSupplierId() == null) {
            throw new RuntimeException("请选择供应商");
        }
        //物料必选
        if (priceList.getMaterialId() == null) {
            throw new RuntimeException("请选择物料");
        }
        //含税单价必填
        if (priceList.getPrice() == null) {
            throw new RuntimeException("请输入含税单价");
        }
        //含税单价必须为正数
        if (priceList.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new RuntimeException("含税单价必须大于 0");
        }
        //有效期必填
        if (priceList.getStartDate() == null || priceList.getEndDate() == null) {
            throw new RuntimeException("请选择价目有效期");
        }
        //生效日期不能晚于失效日期
        if (priceList.getStartDate().isAfter(priceList.getEndDate())) {
            throw new RuntimeException("生效日期不能晚于失效日期");
        }
        //供应商不存在直接拦截
        Supplier supplier = supplierMapper.selectById(priceList.getSupplierId());
        if (supplier == null) {
            throw new RuntimeException("供应商不存在");
        }
        //只有合格状态的供应商可维护价目，暂停/淘汰/黑名单均拦截
        if (!"QUALIFIED".equals(supplier.getSupplierStatus())) {
            throw new RuntimeException("仅合格状态的供应商可维护价目");
        }
        //物料不存在直接拦截
        Material material = materialMapper.selectById(priceList.getMaterialId());
        if (material == null) {
            throw new RuntimeException("物料不存在");
        }
        //税率未传时默认取物料档案的默认税率，物料也没配置时兜底 13%
        if (priceList.getTaxRate() == null) {
            priceList.setTaxRate(material.getDefaultTaxRate() != null ? material.getDefaultTaxRate() : new BigDecimal("13.00"));
        } else if (priceList.getTaxRate().compareTo(BigDecimal.ZERO) < 0 || priceList.getTaxRate().compareTo(new BigDecimal("100")) > 0) {
            //传入税率时校验范围 0~100
            throw new RuntimeException("税率需在 0~100 之间");
        }
        //有效期重叠校验：同供应商同物料，旧价目与新增区间有交集即视为重叠
        //交集条件：旧生效日 <= 新失效日 且 旧失效日 >= 新生效日
        Long overlapCount = priceListMapper.selectCount(new LambdaQueryWrapper<PriceList>()
                //供应商相同
                .eq(PriceList::getSupplierId, priceList.getSupplierId())
                //物料相同
                .eq(PriceList::getMaterialId, priceList.getMaterialId())
                //旧价目的生效日 <= 新价目的失效日
                .le(PriceList::getStartDate, priceList.getEndDate())
                //旧价目的失效日 >= 新价目的生效日
                .ge(PriceList::getEndDate, priceList.getStartDate()));
        if (overlapCount > 0) {
            throw new RuntimeException("该供应商的该物料已存在有效期重叠的价目，请调整起止日期");
        }
        //全部校验通过后落库，create_time 由数据库默认值填充
        return priceListMapper.insert(priceList);
    }

    /**
     * 修改价目（供应商与物料不允许修改，只调整单价、税率、有效期与备注）
     * @param priceList 价目信息
     * @return 影响行数
     */
    @Override
    public int updatePriceList(PriceList priceList) {
        //价目ID必填，否则无法定位要修改的记录
        if (priceList.getPriceId() == null) {
            throw new RuntimeException("价目ID不能为空");
        }
        //含税单价必填
        if (priceList.getPrice() == null) {
            throw new RuntimeException("请输入含税单价");
        }
        //含税单价必须为正数
        if (priceList.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new RuntimeException("含税单价必须大于 0");
        }
        //有效期必填
        if (priceList.getStartDate() == null || priceList.getEndDate() == null) {
            throw new RuntimeException("请选择价目有效期");
        }
        //生效日期不能晚于失效日期
        if (priceList.getStartDate().isAfter(priceList.getEndDate())) {
            throw new RuntimeException("生效日期不能晚于失效日期");
        }
        //税率超出范围时拦截；为 null 时不更新该列，保持原值
        if (priceList.getTaxRate() != null
                && (priceList.getTaxRate().compareTo(BigDecimal.ZERO) < 0 || priceList.getTaxRate().compareTo(new BigDecimal("100")) > 0)) {
            throw new RuntimeException("税率需在 0~100 之间");
        }
        //先查原记录：确认价目存在，并取得原供应商/物料用于重叠校验
        PriceList existing = priceListMapper.selectById(priceList.getPriceId());
        if (existing == null) {
            throw new RuntimeException("价目不存在");
        }
        //有效期重叠校验：以库中的供应商/物料为准，排除自身后判断交集
        Long overlapCount = priceListMapper.selectCount(new LambdaQueryWrapper<PriceList>()
                //供应商相同（取原记录，防止前端篡改归属）
                .eq(PriceList::getSupplierId, existing.getSupplierId())
                //物料相同（取原记录）
                .eq(PriceList::getMaterialId, existing.getMaterialId())
                //旧价目的生效日 <= 本次修改后的失效日
                .le(PriceList::getStartDate, priceList.getEndDate())
                //旧价目的失效日 >= 本次修改后的生效日
                .ge(PriceList::getEndDate, priceList.getStartDate())
                //排除自身，否则改价时总会和自己比较而误判重叠
                .ne(PriceList::getPriceId, priceList.getPriceId()));
        if (overlapCount > 0) {
            throw new RuntimeException("该供应商的该物料已存在有效期重叠的价目，请调整起止日期");
        }
        //归属不允许编辑：置空后 updateById 会忽略这两列，防止前端篡改供应商或物料
        priceList.setSupplierId(null);
        priceList.setMaterialId(null);
        //更新单价、税率、有效期、备注（updateById 只更新非 null 字段）
        return priceListMapper.updateById(priceList);
    }

    /**
     * 删除价目（物理删除，删除后不可恢复）
     * @param priceIds 价目ID数组
     * @return 影响行数
     */
    @Override
    public int deletePriceListByIds(Long[] priceIds) {
        //批量物理删除：价目表无删除标记字段，删除即从表中移除
        return priceListMapper.deleteBatchIds(Arrays.asList(priceIds));
    }
}
