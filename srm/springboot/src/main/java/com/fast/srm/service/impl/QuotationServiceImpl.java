package com.fast.srm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fast.srm.config.ComparisonConfig;
import com.fast.srm.domain.Inquiry;
import com.fast.srm.domain.InquiryItem;
import com.fast.srm.domain.InquirySupplier;
import com.fast.srm.domain.Quotation;
import com.fast.srm.domain.QuotationComparison;
import com.fast.srm.domain.QuotationItem;
import com.fast.srm.domain.Supplier;
import com.fast.srm.mapper.InquiryItemMapper;
import com.fast.srm.mapper.InquiryMapper;
import com.fast.srm.mapper.InquirySupplierMapper;
import com.fast.srm.mapper.QuotationItemMapper;
import com.fast.srm.mapper.QuotationMapper;
import com.fast.srm.mapper.SupplierMapper;
import com.fast.srm.service.IQuotationService;
import com.fast.system.constants.RoleIdConstants;
import com.fast.system.utils.SecurityUtils;
import jakarta.annotation.Resource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 供应商报价单 service实现方法
 */
@Service
public class QuotationServiceImpl implements IQuotationService {
    @Resource
    private QuotationMapper quotationMapper;

    @Resource
    private QuotationItemMapper quotationItemMapper;

    @Resource
    private InquiryMapper inquiryMapper;

    @Resource
    private InquiryItemMapper inquiryItemMapper;

    @Resource
    private InquirySupplierMapper inquirySupplierMapper;

    @Resource
    private SupplierMapper supplierMapper;

    @Resource
    private ComparisonConfig comparisonConfig;

    /**
     * 查询询价单下的报价列表（含明细）
     * @param inquiryId 询价单ID
     * @return 报价列表
     */
    @Override
    public List<Quotation> selectQuotationList(Long inquiryId) {
        //询价单ID必传
        if (inquiryId == null) {
            throw new RuntimeException("询价单ID不能为空");
        }
        //按主键查询询价单，用于存在性与数据权限校验
        Inquiry inquiry = inquiryMapper.selectById(inquiryId);
        //询价单不存在时直接报错
        if (inquiry == null) {
            throw new RuntimeException("询价单不存在");
        }
        //数据权限：非管理员只能查看本人负责的询价单
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与询价单归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(inquiry.getBuyerId())) {
            throw new RuntimeException("无权查看他人的询价单");
        }
        //构造报价主表查询条件
        LambdaQueryWrapper<Quotation> wrapper = new LambdaQueryWrapper<>();
        //限定当前询价单下的报价
        wrapper.eq(Quotation::getInquiryId, inquiryId);
        //按主键升序，保证展示顺序与录入顺序一致
        wrapper.orderByAsc(Quotation::getQuotationId);
        //查询报价主表列表
        List<Quotation> list = quotationMapper.selectList(wrapper);
        //无报价时直接返回空列表
        if (list.isEmpty()) {
            return list;
        }
        //收集报价单ID，用于批量查询明细
        List<Long> quotationIds = list.stream().map(Quotation::getQuotationId).collect(Collectors.toList());
        //构造明细查询条件
        LambdaQueryWrapper<QuotationItem> itemWrapper = new LambdaQueryWrapper<>();
        //限定当前询价单下的全部报价明细
        itemWrapper.in(QuotationItem::getQuotationId, quotationIds);
        //按主键升序，保证明细顺序稳定
        itemWrapper.orderByAsc(QuotationItem::getQuotationItemId);
        //批量查询报价明细
        List<QuotationItem> items = quotationItemMapper.selectList(itemWrapper);
        //按报价单ID分组，便于逐条挂载
        Map<Long, List<QuotationItem>> itemMap = items.stream()
                .collect(Collectors.groupingBy(QuotationItem::getQuotationId));
        //逐条挂载明细，无明细时给空列表
        for (Quotation quotation : list) {
            quotation.setItems(itemMap.getOrDefault(quotation.getQuotationId(), new ArrayList<>()));
        }
        //返回含明细的报价列表
        return list;
    }

    /**
     * 保存报价（新增或覆盖更新，仅报价中且未截止）
     * @param quotation 报价单（含明细）
     * @return 影响行数
     */
    @Override
    @Transactional
    public int saveQuotation(Quotation quotation) {
        //询价单ID必传
        if (quotation.getInquiryId() == null) {
            throw new RuntimeException("询价单ID不能为空");
        }
        //供应商ID必传
        if (quotation.getSupplierId() == null) {
            throw new RuntimeException("供应商不能为空");
        }
        //按主键查询询价单，用于状态、截止时间与归属校验
        Inquiry inquiry = inquiryMapper.selectById(quotation.getInquiryId());
        //询价单不存在时直接报错
        if (inquiry == null) {
            throw new RuntimeException("询价单不存在");
        }
        //仅报价中状态可录入报价
        if (!"QUOTING".equals(inquiry.getStatus())) {
            throw new RuntimeException("仅报价中状态的询价单可录入报价");
        }
        //报价截止后锁定录入入口
        if (inquiry.getDeadline() == null || !new Date().before(inquiry.getDeadline())) {
            throw new RuntimeException("报价已截止，不可录入");
        }
        //数据权限：非管理员只能代录本人负责的询价单
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与询价单归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(inquiry.getBuyerId())) {
            throw new RuntimeException("无权操作他人的询价单");
        }
        //构造邀请记录查询条件
        LambdaQueryWrapper<InquirySupplier> inviteWrapper = new LambdaQueryWrapper<>();
        //限定当前询价单
        inviteWrapper.eq(InquirySupplier::getInquiryId, quotation.getInquiryId());
        //限定当前供应商
        inviteWrapper.eq(InquirySupplier::getSupplierId, quotation.getSupplierId());
        //查询受邀记录，报价供应商必须已被邀请
        InquirySupplier invite = inquirySupplierMapper.selectOne(inviteWrapper);
        //不在受邀名单内时拒绝录入
        if (invite == null) {
            throw new RuntimeException("报价供应商不在受邀名单内");
        }
        //报价来源必填且必须是约定枚举（电话/邮件/现场）
        if (!StringUtils.hasText(quotation.getQuoteSource())
                || !Arrays.asList("PHONE", "EMAIL", "ONSITE").contains(quotation.getQuoteSource())) {
            throw new RuntimeException("请选择正确的报价来源");
        }
        //报价明细不能为空
        if (quotation.getItems() == null || quotation.getItems().isEmpty()) {
            throw new RuntimeException("报价明细不能为空");
        }
        //构造询价明细查询条件
        LambdaQueryWrapper<InquiryItem> inquiryItemWrapper = new LambdaQueryWrapper<>();
        //限定当前询价单下的明细
        inquiryItemWrapper.eq(InquiryItem::getInquiryId, quotation.getInquiryId());
        //查询询价明细，用于校验归属与填充物料快照
        List<InquiryItem> inquiryItems = inquiryItemMapper.selectList(inquiryItemWrapper);
        //按询价明细ID建立索引
        Map<Long, InquiryItem> inquiryItemMap = new HashMap<>();
        //逐条放入索引
        for (InquiryItem inquiryItem : inquiryItems) {
            inquiryItemMap.put(inquiryItem.getItemId(), inquiryItem);
        }
        //已报价的询价明细ID集合，避免重复行
        Set<Long> inquiryItemIds = new HashSet<>();
        //待插入的报价明细（快照与金额统一由后端计算）
        List<QuotationItem> rows = new ArrayList<>();
        //报价总额初始为 0
        BigDecimal totalAmount = BigDecimal.ZERO;
        //逐条校验报价明细并组装
        for (QuotationItem item : quotation.getItems()) {
            //询价明细ID必填
            if (item.getInquiryItemId() == null) {
                throw new RuntimeException("报价明细的询价明细ID不能为空");
            }
            //同一询价明细只允许报一次
            if (!inquiryItemIds.add(item.getInquiryItemId())) {
                throw new RuntimeException("同一询价明细不能重复报价");
            }
            //按ID查找对应的询价明细
            InquiryItem source = inquiryItemMap.get(item.getInquiryItemId());
            //报价明细必须属于当前询价单
            if (source == null) {
                throw new RuntimeException("报价明细不属于当前询价单");
            }
            //含税单价必填且必须大于 0
            if (item.getPrice() == null || item.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
                throw new RuntimeException("含税单价必须大于 0");
            }
            //税率必填且不能小于 0
            if (item.getTaxRate() == null || item.getTaxRate().compareTo(BigDecimal.ZERO) < 0) {
                throw new RuntimeException("税率不能小于 0");
            }
            //承诺交期必填且必须大于 0
            if (item.getDeliveryDays() == null || item.getDeliveryDays() <= 0) {
                throw new RuntimeException("承诺交期必须大于 0");
            }
            //组装报价明细，物料快照取询价明细，防止前端伪造
            QuotationItem row = new QuotationItem();
            //关联询价明细ID
            row.setInquiryItemId(item.getInquiryItemId());
            //物料ID取询价明细
            row.setMaterialId(source.getMaterialId());
            //物料编码快照取询价明细
            row.setMaterialCode(source.getMaterialCode());
            //物料名称快照取询价明细
            row.setMaterialName(source.getMaterialName());
            //规格型号快照取询价明细
            row.setSpec(source.getSpec());
            //单位快照取询价明细
            row.setUnit(source.getUnit());
            //写入含税单价
            row.setPrice(item.getPrice());
            //写入税率
            row.setTaxRate(item.getTaxRate());
            //写入承诺交期
            row.setDeliveryDays(item.getDeliveryDays());
            //行含税金额 = 数量 × 含税单价，四舍五入保留 2 位
            row.setAmount(source.getQuantity().multiply(item.getPrice()).setScale(2, RoundingMode.HALF_UP));
            //写入行备注
            row.setRemark(item.getRemark());
            //累加报价总额
            totalAmount = totalAmount.add(row.getAmount());
            //加入待插入列表
            rows.add(row);
        }
        //构造已有报价查询条件
        LambdaQueryWrapper<Quotation> quotationWrapper = new LambdaQueryWrapper<>();
        //限定当前询价单
        quotationWrapper.eq(Quotation::getInquiryId, quotation.getInquiryId());
        //限定当前供应商
        quotationWrapper.eq(Quotation::getSupplierId, quotation.getSupplierId());
        //查询已有报价，存在则覆盖更新
        Quotation old = quotationMapper.selectOne(quotationWrapper);
        //主表影响行数
        int rowsAffected;
        //报价单ID（更新复用原ID，新增由主键回填）
        Long quotationId;
        //已有报价走覆盖更新
        if (old != null) {
            //构造更新对象，仅传允许修改的字段
            Quotation update = new Quotation();
            //按主键定位报价单
            update.setQuotationId(old.getQuotationId());
            //更新报价来源
            update.setQuoteSource(quotation.getQuoteSource());
            //更新付款条件
            update.setPaymentTerms(quotation.getPaymentTerms());
            //更新报价有效期
            update.setValidUntil(quotation.getValidUntil());
            //更新报价总额（后端重算）
            update.setTotalAmount(totalAmount);
            //更新备注
            update.setRemark(quotation.getRemark());
            //执行主表更新（单号、供应商快照、代录人不参与更新）
            rowsAffected = quotationMapper.updateById(update);
            //复用原报价单ID
            quotationId = old.getQuotationId();
            //构造旧明细删除条件
            LambdaQueryWrapper<QuotationItem> deleteWrapper = new LambdaQueryWrapper<>();
            //限定当前报价单下的明细
            deleteWrapper.eq(QuotationItem::getQuotationId, quotationId);
            //删除旧明细，实现覆盖式重建
            quotationItemMapper.delete(deleteWrapper);
        } else {
            //按ID查询供应商档案，用于填充快照
            Supplier supplier = supplierMapper.selectById(quotation.getSupplierId());
            //供应商不存在时提示重新选择
            if (supplier == null) {
                throw new RuntimeException("供应商不存在，请重新选择");
            }
            //构造新增对象
            Quotation insert = new Quotation();
            //关联询价单ID
            insert.setInquiryId(quotation.getInquiryId());
            //关联供应商ID
            insert.setSupplierId(supplier.getSupplierId());
            //供应商编码快照
            insert.setSupplierCode(supplier.getSupplierCode());
            //供应商名称快照
            insert.setSupplierName(supplier.getSupplierName());
            //写入报价来源
            insert.setQuoteSource(quotation.getQuoteSource());
            //写入付款条件
            insert.setPaymentTerms(quotation.getPaymentTerms());
            //写入报价有效期
            insert.setValidUntil(quotation.getValidUntil());
            //写入报价总额（后端计算）
            insert.setTotalAmount(totalAmount);
            //写入备注
            insert.setRemark(quotation.getRemark());
            //代录人为当前登录用户
            insert.setCreateBy(SecurityUtils.getUserId());
            //单号前缀：QT+当天日期（yyyyMMdd）
            String prefix = "QT" + new SimpleDateFormat("yyyyMMdd").format(new Date());
            //影响行数先置 0
            rowsAffected = 0;
            //单号冲突时最多重试3次
            for (int i = 0; i < 3; i++) {
                //查询当天已存在的最大单号
                String maxNo = quotationMapper.selectMaxQuotationNo(prefix);
                //无当天单号从1开始，否则在最大流水上+1
                int seq = maxNo == null ? 1 : Integer.parseInt(maxNo.substring(prefix.length())) + 1;
                //拼接4位当日流水，如 QT202611290001
                insert.setQuotationNo(prefix + String.format("%04d", seq));
                try {
                    //插入主表，主键自动回填到 quotationId
                    rowsAffected = quotationMapper.insert(insert);
                    //插入成功立即结束重试循环
                    break;
                } catch (DuplicateKeyException e) {
                    //单号被并发请求占用，重新取号重试
                    if (i == 2) {
                        //3次均冲突则提示用户重试
                        throw new RuntimeException("报价单号生成失败，请重试");
                    }
                }
            }
            //新增后从主表回填的报价单ID
            quotationId = insert.getQuotationId();
        }
        //逐条插入报价明细
        for (QuotationItem row : rows) {
            //清空前端可能传入的明细主键，交由数据库自增
            row.setQuotationItemId(null);
            //关联报价单ID
            row.setQuotationId(quotationId);
            //插入明细
            quotationItemMapper.insert(row);
        }
        //构造受邀记录更新条件
        LambdaUpdateWrapper<InquirySupplier> updateWrapper = new LambdaUpdateWrapper<>();
        //限定当前询价单
        updateWrapper.eq(InquirySupplier::getInquiryId, quotation.getInquiryId());
        //限定当前供应商
        updateWrapper.eq(InquirySupplier::getSupplierId, quotation.getSupplierId());
        //回写「已报价」标记
        updateWrapper.set(InquirySupplier::getQuoted, 1);
        //执行邀请记录更新
        inquirySupplierMapper.update(null, updateWrapper);
        //返回主表影响行数
        return rowsAffected;
    }

    /**
     * 询价比价：物料横向对比各供应商报价，标识最低价/最快交期并计算综合得分排名
     * @param inquiryId 询价单ID
     * @return 比价结果
     */
    @Override
    public QuotationComparison selectComparison(Long inquiryId) {
        //校验询价单ID
        if (inquiryId == null) {
            //ID 为空时直接报错
            throw new RuntimeException("询价单ID不能为空");
        }
        //按主键查询询价单，用于存在性与数据权限校验
        Inquiry inquiry = inquiryMapper.selectById(inquiryId);
        //询价单不存在时无法比价
        if (inquiry == null) {
            //提示询价单不存在
            throw new RuntimeException("询价单不存在");
        }
        //数据权限：管理员可查看全部询价单
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //非管理员必须与询价单归属采购员一致
                && !SecurityUtils.getUserId().equals(inquiry.getBuyerId())) {
            //不一致时拒绝访问
            throw new RuntimeException("无权查看他人的询价单");
        }
        //价格分权重取自 application.yml 的 srm.comparison，未配置时默认 70
        BigDecimal priceWeight = comparisonConfig.getPriceWeight()
                == null ? new BigDecimal("70") : comparisonConfig.getPriceWeight();
        //交期分权重取自 application.yml 的 srm.comparison，未配置时默认 30
        BigDecimal deliveryWeight = comparisonConfig.getDeliveryWeight()
                == null ? new BigDecimal("30") : comparisonConfig.getDeliveryWeight();
        //百分比换算常量：分数 = 比值 × 100，权重换算需除以 100
        BigDecimal hundred = new BigDecimal("100");
        //创建比价结果对象
        QuotationComparison comparison = new QuotationComparison();
        //填充询价单ID
        comparison.setInquiryId(inquiry.getInquiryId());
        //填充询价单号
        comparison.setInquiryNo(inquiry.getInquiryNo());
        //填充询价标题
        comparison.setTitle(inquiry.getTitle());
        //填充询价状态
        comparison.setStatus(inquiry.getStatus());
        //填充报价截止时间
        comparison.setDeadline(inquiry.getDeadline());
        //回填本次使用的价格分权重，供前端展示计算口径
        comparison.setPriceWeight(priceWeight);
        //回填本次使用的交期分权重，供前端展示计算口径
        comparison.setDeliveryWeight(deliveryWeight);
        //构造询价明细查询条件
        LambdaQueryWrapper<InquiryItem> inquiryItemWrapper = new LambdaQueryWrapper<>();
        //限定当前询价单的明细
        inquiryItemWrapper.eq(InquiryItem::getInquiryId, inquiryId);
        //按主键升序，保证比价矩阵行顺序稳定
        inquiryItemWrapper.orderByAsc(InquiryItem::getItemId);
        //查询询价明细（比价矩阵的行）
        List<InquiryItem> inquiryItems = inquiryItemMapper.selectList(inquiryItemWrapper);
        //构造报价主表查询条件
        LambdaQueryWrapper<Quotation> quotationWrapper = new LambdaQueryWrapper<>();
        //限定当前询价单下的报价
        quotationWrapper.eq(Quotation::getInquiryId, inquiryId);
        //按主键升序，保证比价矩阵列顺序稳定
        quotationWrapper.orderByAsc(Quotation::getQuotationId);
        //查询报价主表（比价矩阵的列）
        List<Quotation> quotations = quotationMapper.selectList(quotationWrapper);
        //报价明细索引：报价单ID → 询价明细ID → 报价明细
        Map<Long, Map<Long, QuotationItem>> quoteIndex = new HashMap<>();
        //有报价时才查询报价明细，无报价时保持空索引
        if (!quotations.isEmpty()) {
            //收集报价单ID，用于批量查询报价明细
            List<Long> quotationIds = quotations.stream()
                    .map(Quotation::getQuotationId).collect(Collectors.toList());
            //构造报价明细查询条件
            LambdaQueryWrapper<QuotationItem> quotationItemWrapper = new LambdaQueryWrapper<>();
            //限定当前询价单下的全部报价明细
            quotationItemWrapper.in(QuotationItem::getQuotationId, quotationIds);
            //按主键升序，保证明细顺序稳定
            quotationItemWrapper.orderByAsc(QuotationItem::getQuotationItemId);
            //批量查询全部报价明细
            List<QuotationItem> quotationItems = quotationItemMapper.selectList(quotationItemWrapper);
            //逐条写入索引
            for (QuotationItem quotationItem : quotationItems) {
                //报价单维度先取子索引，不存在时新建
                Map<Long, QuotationItem> subIndex =
                        quoteIndex.computeIfAbsent(quotationItem.getQuotationId(), key -> new HashMap<>());
                //询价明细维度放入报价明细
                subIndex.put(quotationItem.getInquiryItemId(), quotationItem);
            }
        }
        //物料比价明细列表（每个物料一行）
        List<QuotationComparison.ItemRow> itemRows = new ArrayList<>();
        //逐个物料组装比价行
        for (InquiryItem inquiryItem : inquiryItems) {
            //创建物料行对象
            QuotationComparison.ItemRow itemRow = new QuotationComparison.ItemRow();
            //填充询价明细ID
            itemRow.setItemId(inquiryItem.getItemId());
            //填充物料编码快照
            itemRow.setMaterialCode(inquiryItem.getMaterialCode());
            //填充物料名称快照
            itemRow.setMaterialName(inquiryItem.getMaterialName());
            //填充规格型号快照
            itemRow.setSpec(inquiryItem.getSpec());
            //填充单位快照
            itemRow.setUnit(inquiryItem.getUnit());
            //填充询价数量
            itemRow.setQuantity(inquiryItem.getQuantity());
            //本行报价单元格列表
            List<QuotationComparison.QuoteCell> cells = new ArrayList<>();
            //本行最低含税单价，初始为空
            BigDecimal lowestPrice = null;
            //本行最低价供应商ID，初始为空
            Long lowestSupplierId = null;
            //本行最快交期天数，初始为空
            Integer fastestDays = null;
            //本行最快交期供应商ID，初始为空
            Long fastestSupplierId = null;
            //按供应商（报价单）顺序逐列填充本行单元格
            for (Quotation quotation : quotations) {
                //取该报价单的明细索引
                Map<Long, QuotationItem> subIndex = quoteIndex.get(quotation.getQuotationId());
                //取该供应商在本物料的报价明细
                QuotationItem quote = subIndex == null ? null : subIndex.get(inquiryItem.getItemId());
                //该供应商未对本物料报价时跳过
                if (quote == null) continue;
                //创建报价单元格对象
                QuotationComparison.QuoteCell cell = new QuotationComparison.QuoteCell();
                //填充供应商ID
                cell.setSupplierId(quotation.getSupplierId());
                //填充含税单价（取报价快照）
                cell.setPrice(quote.getPrice());
                //填充税率（取报价快照）
                cell.setTaxRate(quote.getTaxRate());
                //填充承诺交期天数（取报价快照）
                cell.setDeliveryDays(quote.getDeliveryDays());
                //填充行含税金额（取报价快照）
                cell.setAmount(quote.getAmount());
                //填充行备注
                cell.setRemark(quote.getRemark());
                //判断是否刷新本行最低价：首次出现或严格低于当前最低价
                if (lowestPrice == null || quote.getPrice().compareTo(lowestPrice) < 0) {
                    //记录新的最低含税单价
                    lowestPrice = quote.getPrice();
                    //记录新的最低价供应商ID
                    lowestSupplierId = quotation.getSupplierId();
                }
                //判断是否刷新本行最快交期：首次出现或严格快于当前最快交期
                if (fastestDays == null || quote.getDeliveryDays() < fastestDays) {
                    //记录新的最快交期天数
                    fastestDays = quote.getDeliveryDays();
                    //记录新的最快交期供应商ID
                    fastestSupplierId = quotation.getSupplierId();
                }
                //将单元格加入本行报价列表
                cells.add(cell);
            }
            //第二遍遍历单元格：为并列最低价与最快交期打标，便于前端高亮
            for (QuotationComparison.QuoteCell cell : cells) {
                //价格等于本行最低价时标记「最低」
                cell.setLowest(lowestPrice != null && cell.getPrice().compareTo(lowestPrice) == 0);
                //交期等于本行最快交期时标记「最快」
                cell.setFastest(fastestDays != null && cell.getDeliveryDays().equals(fastestDays));
            }
            //回填本行最低含税单价
            itemRow.setLowestPrice(lowestPrice);
            //回填本行最低价供应商ID
            itemRow.setLowestSupplierId(lowestSupplierId);
            //回填本行最快交期天数
            itemRow.setFastestDays(fastestDays);
            //回填本行最快交期供应商ID
            itemRow.setFastestSupplierId(fastestSupplierId);
            //挂载本行报价列表
            itemRow.setQuotes(cells);
            //将本行加入物料比价明细列表
            itemRows.add(itemRow);
        }
        //供应商比价汇总列表
        List<QuotationComparison.SupplierRow> supplierRows = new ArrayList<>();
        //满分基准：本单最低报价总额，初始为空
        BigDecimal minTotalAmount = null;
        //满分基准：本单最短平均交期，初始为空
        BigDecimal minAvgDays = null;
        //按报价单逐家组装供应商汇总，同步维护满分基准
        for (Quotation quotation : quotations) {
            //创建供应商汇总行对象
            QuotationComparison.SupplierRow supplierRow = new QuotationComparison.SupplierRow();
            //填充供应商ID
            supplierRow.setSupplierId(quotation.getSupplierId());
            //填充供应商名称快照
            supplierRow.setSupplierName(quotation.getSupplierName());
            //填充供应商编码快照
            supplierRow.setSupplierCode(quotation.getSupplierCode());
            //填充报价单号
            supplierRow.setQuotationNo(quotation.getQuotationNo());
            //填充报价总额，空值兜底为 0
            supplierRow.setTotalAmount(quotation.getTotalAmount() == null ? BigDecimal.ZERO : quotation.getTotalAmount());
            //填充付款条件
            supplierRow.setPaymentTerms(quotation.getPaymentTerms());
            //填充报价有效期
            supplierRow.setValidUntil(quotation.getValidUntil());
            //填充报价来源（电话/邮件/现场）
            supplierRow.setQuoteSource(quotation.getQuoteSource());
            //取该供应商的报价明细索引
            Map<Long, QuotationItem> subIndex = quoteIndex.get(quotation.getQuotationId());
            //已报价行数：无明细索引时为 0
            int quotedRows = subIndex == null ? 0 : subIndex.size();
            //回填已报价行数
            supplierRow.setQuotedRows(quotedRows);
            //回填询价明细总行数（与已报价行数共同构成报价覆盖率）
            supplierRow.setTotalRows(inquiryItems.size());
            //平均交期初始为 0
            BigDecimal avgDeliveryDays = BigDecimal.ZERO;
            //有报价行时才计算平均交期
            if (quotedRows > 0) {
                //交期天数累加器，初始为 0
                BigDecimal daysSum = BigDecimal.ZERO;
                //逐行累加承诺交期天数
                for (QuotationItem quotationItem : subIndex.values()) {
                    //累加当前行的交期天数
                    daysSum = daysSum.add(new BigDecimal(quotationItem.getDeliveryDays()));
                }
                //平均交期 = 交期总和 ÷ 报价行数，保留 1 位小数
                avgDeliveryDays = daysSum.divide(new BigDecimal(quotedRows), 1, RoundingMode.HALF_UP);
            }
            //回填平均交期
            supplierRow.setAvgDeliveryDays(avgDeliveryDays);
            //报价总额大于 0 且低于当前基准时，刷新最低报价总额基准
            if (supplierRow.getTotalAmount().compareTo(BigDecimal.ZERO) > 0
                    && (minTotalAmount == null || supplierRow.getTotalAmount().compareTo(minTotalAmount) < 0)) {
                //记录新的最低报价总额
                minTotalAmount = supplierRow.getTotalAmount();
            }
            //平均交期大于 0 且快于当前基准时，刷新最短平均交期基准
            if (avgDeliveryDays.compareTo(BigDecimal.ZERO) > 0
                    && (minAvgDays == null || avgDeliveryDays.compareTo(minAvgDays) < 0)) {
                //记录新的最短平均交期
                minAvgDays = avgDeliveryDays;
            }
            //将供应商汇总行加入列表
            supplierRows.add(supplierRow);
        }
        //逐家计算价格分、交期分与综合得分
        for (QuotationComparison.SupplierRow supplierRow : supplierRows) {
            //价格分初始为 0
            BigDecimal priceScore = BigDecimal.ZERO;
            //存在最低价基准且本家总额大于 0 时才计算，避免除零
            if (minTotalAmount != null && supplierRow.getTotalAmount().compareTo(BigDecimal.ZERO) > 0) {
                //价格分 = 最低报价总额 ÷ 本家报价总额 × 100，保留 1 位
                priceScore = minTotalAmount.multiply(hundred).divide(supplierRow.getTotalAmount(), 1, RoundingMode.HALF_UP);
            }
            //交期分初始为 0
            BigDecimal deliveryScore = BigDecimal.ZERO;
            //存在最短交期基准且本家平均交期大于 0 时才计算，避免除零
            if (minAvgDays != null && supplierRow.getAvgDeliveryDays().compareTo(BigDecimal.ZERO) > 0) {
                //交期分 = 最短平均交期 ÷ 本家平均交期 × 100，保留 1 位
                deliveryScore = minAvgDays.multiply(hundred).divide(supplierRow.getAvgDeliveryDays(), 1, RoundingMode.HALF_UP);
            }
            //回填价格分
            supplierRow.setPriceScore(priceScore);
            //回填交期分
            supplierRow.setDeliveryScore(deliveryScore);
            //综合得分 = （价格分 × 价格权重% + 交期分 × 交期权重%）÷ 100，保留 1 位
            supplierRow.setTotalScore(priceScore.multiply(priceWeight)
                    //加上交期分 × 交期权重
                    .add(deliveryScore.multiply(deliveryWeight))
                    //除以 100 换算百分比权重并保留 1 位
                    .divide(hundred, 1, RoundingMode.HALF_UP));
        }
        //综合得分降序，同分按报价总额升序，再按供应商ID升序
        supplierRows.sort(Comparator.comparing(QuotationComparison.SupplierRow::getTotalScore).reversed()
                //同分时报价总额低者在前
                .thenComparing(QuotationComparison.SupplierRow::getTotalAmount)
                //再同分时按供应商ID升序保证顺序稳定
                .thenComparing(QuotationComparison.SupplierRow::getSupplierId));
        //按排序结果逐家回填名次
        for (int i = 0; i < supplierRows.size(); i++) {
            //名次 = 排序位置 + 1
            supplierRows.get(i).setRank(i + 1);
        }
        //挂载供应商比价汇总
        comparison.setSuppliers(supplierRows);
        //挂载物料比价明细
        comparison.setItems(itemRows);
        //返回比价结果
        return comparison;
    }
}
