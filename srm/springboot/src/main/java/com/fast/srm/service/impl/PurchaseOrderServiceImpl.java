package com.fast.srm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.Contract;
import com.fast.srm.domain.Inquiry;
import com.fast.srm.domain.InquiryItem;
import com.fast.srm.domain.Material;
import com.fast.srm.domain.PurchaseOrder;
import com.fast.srm.domain.PurchaseOrderItem;
import com.fast.srm.domain.QuotationItem;
import com.fast.srm.domain.Supplier;
import com.fast.srm.mapper.ContractMapper;
import com.fast.srm.mapper.InquiryItemMapper;
import com.fast.srm.mapper.InquiryMapper;
import com.fast.srm.mapper.MaterialMapper;
import com.fast.srm.mapper.PurchaseOrderItemMapper;
import com.fast.srm.mapper.PurchaseOrderMapper;
import com.fast.srm.mapper.QuotationItemMapper;
import com.fast.srm.mapper.SupplierMapper;
import com.fast.srm.service.IPurchaseOrderService;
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
import java.util.Date;
import java.util.List;

/**
 * 采购订单 service实现方法
 */
@Service
public class PurchaseOrderServiceImpl implements IPurchaseOrderService {
    @Resource
    private PurchaseOrderMapper purchaseOrderMapper;

    @Resource
    private PurchaseOrderItemMapper purchaseOrderItemMapper;

    @Resource
    private SupplierMapper supplierMapper;

    @Resource
    private ContractMapper contractMapper;

    @Resource
    private InquiryMapper inquiryMapper;

    @Resource
    private InquiryItemMapper inquiryItemMapper;

    @Resource
    private QuotationItemMapper quotationItemMapper;

    @Resource
    private MaterialMapper materialMapper;

    /**
     * 分页查询订单列表（非管理员只返回本人负责的数据）
     * @param page 分页对象
     * @param query 查询参数
     * @return 分页结果
     */
    @Override
    public Page<PurchaseOrder> selectOrderList(Page<PurchaseOrder> page, PurchaseOrder query) {
        //数据权限：非管理员只查询本人负责的订单
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())) {
            //把当前用户ID写入查询条件，由 SQL 按 buyer_id 过滤
            query.setBuyerScopeId(SecurityUtils.getUserId());
        }
        //执行分页查询并返回结果
        return purchaseOrderMapper.selectOrderList(page, query);
    }

    /**
     * 根据ID查询订单详情（含明细）
     * @param purchaseOrderId 订单ID
     * @return 采购订单
     */
    @Override
    public PurchaseOrder selectOrderById(Long purchaseOrderId) {
        //按主键查询（联表带出采购员与审批人姓名）
        PurchaseOrder order = purchaseOrderMapper.selectOrderById(purchaseOrderId);
        //订单不存在时直接报错，避免后续空指针
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        //数据权限：非管理员只能查看本人负责的订单
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与订单归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(order.getBuyerId())) {
            throw new RuntimeException("无权查看他人的订单");
        }
        //按订单ID查询明细，按主键升序保证展示顺序稳定
        List<PurchaseOrderItem> items = purchaseOrderItemMapper.selectList(new LambdaQueryWrapper<PurchaseOrderItem>()
                .eq(PurchaseOrderItem::getOrderId, purchaseOrderId)
                .orderByAsc(PurchaseOrderItem::getId));
        //把明细挂到主表上返回
        order.setItems(items);
        //返回订单详情
        return order;
    }

    /**
     * 新增订单（系统生成单号，固定为草稿状态，明细随主表一次保存）
     * @param order 采购订单（含明细）
     * @return 影响行数
     */
    @Override
    @Transactional
    public int insertOrder(PurchaseOrder order) {
        //校验供应商必选
        if (order.getSupplierId() == null) {
            throw new RuntimeException("请选择供应商");
        }
        //按供应商ID查询档案，用于状态校验与快照
        Supplier supplier = supplierMapper.selectById(order.getSupplierId());
        //供应商不存在时提示重新选择
        if (supplier == null) {
            throw new RuntimeException("供应商不存在，请重新选择");
        }
        //只有合格供应商才能创建订单
        if (!"QUALIFIED".equals(supplier.getSupplierStatus())) {
            throw new RuntimeException("当前供应商不是合格状态，不能创建订单");
        }
        //关联合同可选，选中时查询合同用于状态与归属校验
        Contract contract = null;
        if (order.getContractId() != null) {
            contract = contractMapper.selectById(order.getContractId());
            //合同不存在时提示重新选择
            if (contract == null) {
                throw new RuntimeException("关联合同不存在，请重新选择");
            }
            //仅已生效合同可关联订单
            if (!"EFFECTIVE".equals(contract.getStatus())) {
                throw new RuntimeException("仅已生效的合同可关联订单");
            }
            //合同供应商必须与订单供应商一致
            if (!contract.getSupplierId().equals(order.getSupplierId())) {
                throw new RuntimeException("关联合同的供应商与订单供应商不一致");
            }
        }
        //明细至少保留一行
        if (order.getItems() == null || order.getItems().isEmpty()) {
            throw new RuntimeException("请至少添加一行订单明细");
        }
        //订单总金额，由各行含税金额累加得到
        BigDecimal totalAmount = BigDecimal.ZERO;
        //税率上限，用于校验录入是否合法
        BigDecimal maxTaxRate = new BigDecimal("100");
        //逐行校验明细并计算金额
        for (PurchaseOrderItem item : order.getItems()) {
            //物料必选
            if (item.getMaterialId() == null) {
                throw new RuntimeException("请选择订单明细物料");
            }
            //按物料ID查询档案，用于快照与存在性校验
            Material material = materialMapper.selectById(item.getMaterialId());
            //物料不存在时提示重新选择
            if (material == null) {
                throw new RuntimeException("物料不存在，请重新选择");
            }
            //数量必须大于0
            if (item.getQuantity() == null || item.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                throw new RuntimeException("明细数量必须大于0");
            }
            //含税单价不能为空且不能为负数
            if (item.getPrice() == null || item.getPrice().compareTo(BigDecimal.ZERO) < 0) {
                throw new RuntimeException("明细含税单价不能为空且不能为负数");
            }
            //税率允许为空，为空时按0处理
            BigDecimal taxRate = item.getTaxRate() == null ? BigDecimal.ZERO : item.getTaxRate();
            //税率必须在0到100之间
            if (taxRate.compareTo(BigDecimal.ZERO) < 0 || taxRate.compareTo(maxTaxRate) > 0) {
                throw new RuntimeException("明细税率必须在0到100之间");
            }
            //需求交期必填
            if (item.getDeliveryDate() == null) {
                throw new RuntimeException("明细需求交期不能为空");
            }
            //写入物料快照，避免物料改名影响历史订单
            item.setMaterialCode(material.getMaterialCode());
            item.setMaterialName(material.getMaterialName());
            item.setSpec(material.getSpec());
            item.setUnit(material.getUnit());
            //保存校验后的税率
            item.setTaxRate(taxRate);
            //行含税金额 = 数量 × 含税单价，四舍五入保留2位
            item.setAmount(item.getQuantity().multiply(item.getPrice()).setScale(2, RoundingMode.HALF_UP));
            //累加到订单总金额
            totalAmount = totalAmount.add(item.getAmount());
        }
        //新建订单主键由数据库自增，忽略前端传入的主键
        order.setPurchaseOrderId(null);
        //写入供应商编码与名称快照
        order.setSupplierCode(supplier.getSupplierCode());
        order.setSupplierName(supplier.getSupplierName());
        //采购员默认为当前登录用户，同时作为数据权限归属
        order.setBuyerId(SecurityUtils.getUserId());
        //写入合同单号快照，未关联合同时置空
        order.setContractNo(contract == null ? null : contract.getContractNo());
        //手工建单不记录来源询价，来源单据由定标生成入口写入
        order.setSourceInquiryId(null);
        order.setSourceInquiryNo(null);
        //订单金额以明细汇总为准，忽略前端传入的金额
        order.setAmount(totalAmount);
        //新建订单固定为草稿状态
        order.setStatus("DRAFT");
        //审批状态初始为待审批（0）
        order.setAuditStatus(0);
        //新建阶段不接受审批与关闭字段，统一置空
        order.setAuditBy(null);
        order.setAuditTime(null);
        order.setAuditRemark(null);
        order.setCloseReason(null);
        //创建时间由数据库默认值生成
        order.setCreateTime(null);
        //单号前缀：PO+当天日期（yyyyMMdd）
        String prefix = "PO" + new SimpleDateFormat("yyyyMMdd").format(new Date());
        //影响行数，插入成功后赋值
        int rows = 0;
        //单号冲突时最多重试3次
        for (int i = 0; i < 3; i++) {
            //查询当天已存在的最大单号
            String maxNo = purchaseOrderMapper.selectMaxOrderNo(prefix);
            //无当天单号从1开始，否则在最大流水上+1
            int seq = maxNo == null ? 1 : Integer.parseInt(maxNo.substring(prefix.length())) + 1;
            //拼接4位当日流水，如 PO202611300001
            order.setOrderNo(prefix + String.format("%04d", seq));
            try {
                //插入主表，主键自动回填到 purchaseOrderId
                rows = purchaseOrderMapper.insert(order);
                //插入成功立即结束重试循环
                break;
            } catch (DuplicateKeyException e) {
                //单号被并发请求占用，重新取号重试
                if (i == 2) {
                    //3次均冲突则提示用户重试
                    throw new RuntimeException("订单单号生成失败，请重试");
                }
            }
        }
        //逐行插入订单明细
        for (PurchaseOrderItem item : order.getItems()) {
            //明细主键由数据库自增，忽略前端传入的主键
            item.setId(null);
            //回填所属订单ID
            item.setOrderId(order.getPurchaseOrderId());
            //新订单累计收货数量从0开始
            item.setReceivedQuantity(BigDecimal.ZERO);
            //创建时间由数据库默认值生成
            item.setCreateTime(null);
            //插入明细行
            purchaseOrderItemMapper.insert(item);
        }
        //返回主表影响行数
        return rows;
    }

    /**
     * 修改订单（仅草稿可改，系统字段不接受前端覆盖，明细覆盖式保存）
     * @param order 采购订单（含明细）
     * @return 影响行数
     */
    @Override
    @Transactional
    public int updateOrder(PurchaseOrder order) {
        //订单ID必传
        if (order.getPurchaseOrderId() == null) {
            throw new RuntimeException("订单ID不能为空");
        }
        //查询数据库中的原订单，用于状态与归属校验
        PurchaseOrder old = purchaseOrderMapper.selectById(order.getPurchaseOrderId());
        //原订单不存在时直接报错
        if (old == null) {
            throw new RuntimeException("订单不存在");
        }
        //仅草稿状态可编辑
        if (!"DRAFT".equals(old.getStatus())) {
            throw new RuntimeException("仅草稿状态的订单可编辑");
        }
        //数据权限：非管理员只能修改本人负责的订单
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与订单归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(old.getBuyerId())) {
            throw new RuntimeException("无权修改他人的订单");
        }
        //校验供应商必选
        if (order.getSupplierId() == null) {
            throw new RuntimeException("请选择供应商");
        }
        //按供应商ID查询档案，用于状态校验与快照
        Supplier supplier = supplierMapper.selectById(order.getSupplierId());
        //供应商不存在时提示重新选择
        if (supplier == null) {
            throw new RuntimeException("供应商不存在，请重新选择");
        }
        //只有合格供应商才能创建订单
        if (!"QUALIFIED".equals(supplier.getSupplierStatus())) {
            throw new RuntimeException("当前供应商不是合格状态，不能创建订单");
        }
        //关联合同可选，选中时查询合同用于状态与归属校验
        Contract contract = null;
        if (order.getContractId() != null) {
            contract = contractMapper.selectById(order.getContractId());
            //合同不存在时提示重新选择
            if (contract == null) {
                throw new RuntimeException("关联合同不存在，请重新选择");
            }
            //仅已生效合同可关联订单
            if (!"EFFECTIVE".equals(contract.getStatus())) {
                throw new RuntimeException("仅已生效的合同可关联订单");
            }
            //合同供应商必须与订单供应商一致
            if (!contract.getSupplierId().equals(order.getSupplierId())) {
                throw new RuntimeException("关联合同的供应商与订单供应商不一致");
            }
        }
        //明细至少保留一行
        if (order.getItems() == null || order.getItems().isEmpty()) {
            throw new RuntimeException("请至少添加一行订单明细");
        }
        //订单总金额，由各行含税金额累加得到
        BigDecimal totalAmount = BigDecimal.ZERO;
        //税率上限，用于校验录入是否合法
        BigDecimal maxTaxRate = new BigDecimal("100");
        //逐行校验明细并计算金额
        for (PurchaseOrderItem item : order.getItems()) {
            //物料必选
            if (item.getMaterialId() == null) {
                throw new RuntimeException("请选择订单明细物料");
            }
            //按物料ID查询档案，用于快照与存在性校验
            Material material = materialMapper.selectById(item.getMaterialId());
            //物料不存在时提示重新选择
            if (material == null) {
                throw new RuntimeException("物料不存在，请重新选择");
            }
            //数量必须大于0
            if (item.getQuantity() == null || item.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                throw new RuntimeException("明细数量必须大于0");
            }
            //含税单价不能为空且不能为负数
            if (item.getPrice() == null || item.getPrice().compareTo(BigDecimal.ZERO) < 0) {
                throw new RuntimeException("明细含税单价不能为空且不能为负数");
            }
            //税率允许为空，为空时按0处理
            BigDecimal taxRate = item.getTaxRate() == null ? BigDecimal.ZERO : item.getTaxRate();
            //税率必须在0到100之间
            if (taxRate.compareTo(BigDecimal.ZERO) < 0 || taxRate.compareTo(maxTaxRate) > 0) {
                throw new RuntimeException("明细税率必须在0到100之间");
            }
            //需求交期必填
            if (item.getDeliveryDate() == null) {
                throw new RuntimeException("明细需求交期不能为空");
            }
            //写入物料快照，避免物料改名影响历史订单
            item.setMaterialCode(material.getMaterialCode());
            item.setMaterialName(material.getMaterialName());
            item.setSpec(material.getSpec());
            item.setUnit(material.getUnit());
            //保存校验后的税率
            item.setTaxRate(taxRate);
            //行含税金额 = 数量 × 含税单价，四舍五入保留2位
            item.setAmount(item.getQuantity().multiply(item.getPrice()).setScale(2, RoundingMode.HALF_UP));
            //累加到订单总金额
            totalAmount = totalAmount.add(item.getAmount());
        }
        //按主键更新主表，只更新可由用户维护的字段，且要求仍为草稿状态
        LambdaUpdateWrapper<PurchaseOrder> updateWrapper = new LambdaUpdateWrapper<PurchaseOrder>()
                .eq(PurchaseOrder::getPurchaseOrderId, order.getPurchaseOrderId())
                .eq(PurchaseOrder::getStatus, "DRAFT")
                .set(PurchaseOrder::getSupplierId, order.getSupplierId())
                .set(PurchaseOrder::getSupplierCode, supplier.getSupplierCode())
                .set(PurchaseOrder::getSupplierName, supplier.getSupplierName())
                .set(PurchaseOrder::getContractId, order.getContractId())
                .set(PurchaseOrder::getContractNo, contract == null ? null : contract.getContractNo())
                .set(PurchaseOrder::getDeliveryAddress, order.getDeliveryAddress())
                .set(PurchaseOrder::getPaymentTerms, order.getPaymentTerms())
                .set(PurchaseOrder::getAmount, totalAmount)
                .set(PurchaseOrder::getRemark, order.getRemark());
        //执行主表更新
        int rows = purchaseOrderMapper.update(null, updateWrapper);
        //并发下订单已不在草稿状态时停止后续删除，避免误删明细
        if (rows == 0) {
            throw new RuntimeException("订单状态已变化，请刷新后重试");
        }
        //明细采用覆盖式保存：先删除原明细
        purchaseOrderItemMapper.delete(new LambdaQueryWrapper<PurchaseOrderItem>()
                .eq(PurchaseOrderItem::getOrderId, order.getPurchaseOrderId()));
        //再逐行插入新明细
        for (PurchaseOrderItem item : order.getItems()) {
            //明细主键由数据库自增，忽略前端传入的主键
            item.setId(null);
            //回填所属订单ID
            item.setOrderId(order.getPurchaseOrderId());
            //编辑时不重置累计收货数量，草稿阶段固定为0
            item.setReceivedQuantity(BigDecimal.ZERO);
            //创建时间由数据库默认值生成
            item.setCreateTime(null);
            //插入明细行
            purchaseOrderItemMapper.insert(item);
        }
        //返回主表影响行数
        return rows;
    }

    /**
     * 删除订单（仅草稿，物理删除，级联删除明细）
     * @param purchaseOrderIds 订单ID数组
     * @return 影响行数
     */
    @Override
    @Transactional
    public int deleteOrderByIds(Long[] purchaseOrderIds) {
        //订单ID数组不能为空
        if (purchaseOrderIds == null || purchaseOrderIds.length == 0) {
            throw new RuntimeException("请选择要删除的订单");
        }
        //逐个校验后再删除，避免部分失败留下脏数据
        for (Long purchaseOrderId : purchaseOrderIds) {
            //按主键查询订单
            PurchaseOrder order = purchaseOrderMapper.selectById(purchaseOrderId);
            //订单不存在时提示
            if (order == null) {
                throw new RuntimeException("订单不存在");
            }
            //仅草稿状态可删除
            if (!"DRAFT".equals(order.getStatus())) {
                throw new RuntimeException("仅草稿状态的订单可删除");
            }
            //数据权限：非管理员只能删除本人负责的订单
            if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                    //当前登录用户与订单归属采购员不一致时拒绝
                    && !SecurityUtils.getUserId().equals(order.getBuyerId())) {
                throw new RuntimeException("无权删除他人的订单");
            }
        }
        //逐个删除明细与主表
        int rows = 0;
        for (Long purchaseOrderId : purchaseOrderIds) {
            //先删除订单明细
            purchaseOrderItemMapper.delete(new LambdaQueryWrapper<PurchaseOrderItem>()
                    .eq(PurchaseOrderItem::getOrderId, purchaseOrderId));
            //再删除订单主表
            rows += purchaseOrderMapper.deleteById(purchaseOrderId);
        }
        //返回删除行数
        return rows;
    }

    /**
     * 由定标结果生成订单草稿（带出中标供应商、报价明细与中标价格，同一询价单仅生成一次）
     * @param order 采购订单（含来源询价单ID）
     * @return 生成的采购订单
     */
    @Override
    @Transactional
    public PurchaseOrder convertOrder(PurchaseOrder order) {
        //来源询价单ID必传
        if (order.getSourceInquiryId() == null) {
            throw new RuntimeException("询价单ID不能为空");
        }
        //查询询价单，用于状态与中标结果校验
        Inquiry inquiry = inquiryMapper.selectById(order.getSourceInquiryId());
        //询价单不存在时直接报错
        if (inquiry == null) {
            throw new RuntimeException("询价单不存在");
        }
        //仅已定标状态可生成订单
        if (!"AWARDED".equals(inquiry.getStatus())) {
            throw new RuntimeException("仅已定标的询价可生成订单");
        }
        //同一询价单只允许生成一份订单，防止重复下单
        Long exists = purchaseOrderMapper.selectCount(new LambdaQueryWrapper<PurchaseOrder>()
                //限定当前来源询价单
                .eq(PurchaseOrder::getSourceInquiryId, inquiry.getInquiryId()));
        //已存在订单时拦截
        if (exists != null && exists > 0) {
            throw new RuntimeException("该询价单已生成过订单");
        }
        //中标供应商ID必须存在
        if (inquiry.getAwardSupplierId() == null) {
            throw new RuntimeException("询价单中标供应商缺失，无法生成订单");
        }
        //按中标供应商ID查询档案，用于状态校验与快照
        Supplier supplier = supplierMapper.selectById(inquiry.getAwardSupplierId());
        //中标供应商不存在时提示
        if (supplier == null) {
            throw new RuntimeException("中标供应商不存在");
        }
        //只有合格供应商才能创建订单
        if (!"QUALIFIED".equals(supplier.getSupplierStatus())) {
            throw new RuntimeException("当前供应商不是合格状态，不能创建订单");
        }
        //中标报价单ID必须存在，订单明细价格从中标报价带出
        if (inquiry.getAwardQuotationId() == null) {
            throw new RuntimeException("询价单中标报价缺失，无法生成订单");
        }
        //查询中标报价明细
        List<QuotationItem> quotationItems = quotationItemMapper.selectList(new LambdaQueryWrapper<QuotationItem>()
                .eq(QuotationItem::getQuotationId, inquiry.getAwardQuotationId()));
        //报价明细为空时无法生成订单
        if (quotationItems.isEmpty()) {
            throw new RuntimeException("中标报价明细不存在，无法生成订单");
        }
        //查询询价明细，提供数量与需求交期
        List<InquiryItem> inquiryItems = inquiryItemMapper.selectList(new LambdaQueryWrapper<InquiryItem>()
                .eq(InquiryItem::getInquiryId, inquiry.getInquiryId())
                .orderByAsc(InquiryItem::getItemId));
        //询价明细为空时无法生成订单
        if (inquiryItems.isEmpty()) {
            throw new RuntimeException("询价明细不存在，无法生成订单");
        }
        //关联合同可选，选中时查询合同用于状态与归属校验
        Contract contract = null;
        if (order.getContractId() != null) {
            contract = contractMapper.selectById(order.getContractId());
            //合同不存在时提示重新选择
            if (contract == null) {
                throw new RuntimeException("关联合同不存在，请重新选择");
            }
            //仅已生效合同可关联订单
            if (!"EFFECTIVE".equals(contract.getStatus())) {
                throw new RuntimeException("仅已生效的合同可关联订单");
            }
            //合同供应商必须与中标供应商一致
            if (!contract.getSupplierId().equals(supplier.getSupplierId())) {
                throw new RuntimeException("关联合同的供应商与中标供应商不一致");
            }
        }
        //订单明细列表，按询价明细逐行构建
        List<PurchaseOrderItem> items = new ArrayList<>();
        //订单总金额，由各行含税金额累加得到
        BigDecimal totalAmount = BigDecimal.ZERO;
        //逐行匹配中标报价明细
        for (InquiryItem inquiryItem : inquiryItems) {
            //优先按询价明细ID匹配报价明细
            QuotationItem matched = null;
            for (QuotationItem quotationItem : quotationItems) {
                if (quotationItem.getInquiryItemId() != null
                        && quotationItem.getInquiryItemId().equals(inquiryItem.getItemId())) {
                    matched = quotationItem;
                    break;
                }
            }
            //未匹配到时回退按物料ID匹配，兼容历史缺少询价明细ID的报价
            if (matched == null) {
                for (QuotationItem quotationItem : quotationItems) {
                    if (quotationItem.getMaterialId() != null
                            && quotationItem.getMaterialId().equals(inquiryItem.getMaterialId())) {
                        matched = quotationItem;
                        break;
                    }
                }
            }
            //仍匹配不到说明中标报价不完整，直接拦截
            if (matched == null) {
                throw new RuntimeException("中标报价明细不完整，缺少物料" + inquiryItem.getMaterialName());
            }
            //报价单价不能为空
            if (matched.getPrice() == null) {
                throw new RuntimeException("中标报价单价缺失，无法生成订单");
            }
            //组装订单明细行
            PurchaseOrderItem item = new PurchaseOrderItem();
            //物料与快照取询价明细
            item.setMaterialId(inquiryItem.getMaterialId());
            item.setMaterialCode(inquiryItem.getMaterialCode());
            item.setMaterialName(inquiryItem.getMaterialName());
            item.setSpec(inquiryItem.getSpec());
            item.setUnit(inquiryItem.getUnit());
            //数量与需求交期取询价明细
            item.setQuantity(inquiryItem.getQuantity());
            item.setDeliveryDate(inquiryItem.getDemandDate());
            //单价与税率取中标报价明细
            item.setPrice(matched.getPrice());
            item.setTaxRate(matched.getTaxRate() == null ? BigDecimal.ZERO : matched.getTaxRate());
            //行含税金额 = 数量 × 含税单价，四舍五入保留2位
            item.setAmount(item.getQuantity().multiply(item.getPrice()).setScale(2, RoundingMode.HALF_UP));
            //累加到订单总金额
            totalAmount = totalAmount.add(item.getAmount());
            //加入明细列表
            items.add(item);
        }
        //写入明细列表供后续插入
        order.setItems(items);
        //新建订单主键由数据库自增，忽略前端传入的主键
        order.setPurchaseOrderId(null);
        //写入中标供应商快照，优先取定标时的快照，缺失时回退到供应商档案
        order.setSupplierId(supplier.getSupplierId());
        order.setSupplierCode(StringUtils.hasText(inquiry.getAwardSupplierCode())
                ? inquiry.getAwardSupplierCode() : supplier.getSupplierCode());
        order.setSupplierName(StringUtils.hasText(inquiry.getAwardSupplierName())
                ? inquiry.getAwardSupplierName() : supplier.getSupplierName());
        //订单归属询价单采购员，保持数据权限一致
        order.setBuyerId(inquiry.getBuyerId());
        //记录来源询价单，作为防重复生成的依据
        order.setSourceInquiryId(inquiry.getInquiryId());
        order.setSourceInquiryNo(inquiry.getInquiryNo());
        //写入合同单号快照，未关联合同时置空
        order.setContractNo(contract == null ? null : contract.getContractNo());
        //付款条件为空时沿用询价单的付款条件
        if (!StringUtils.hasText(order.getPaymentTerms())) {
            order.setPaymentTerms(inquiry.getPaymentTerms());
        }
        //订单金额以明细汇总为准，忽略前端传入的金额
        order.setAmount(totalAmount);
        //生成订单固定为草稿状态
        order.setStatus("DRAFT");
        //审批状态初始为待审批（0）
        order.setAuditStatus(0);
        //生成阶段不接受审批与关闭字段，统一置空
        order.setAuditBy(null);
        order.setAuditTime(null);
        order.setAuditRemark(null);
        order.setCloseReason(null);
        //创建时间由数据库默认值生成
        order.setCreateTime(null);
        //单号前缀：PO+当天日期（yyyyMMdd）
        String prefix = "PO" + new SimpleDateFormat("yyyyMMdd").format(new Date());
        //单号冲突时最多重试3次
        for (int i = 0; i < 3; i++) {
            //查询当天已存在的最大单号
            String maxNo = purchaseOrderMapper.selectMaxOrderNo(prefix);
            //无当天单号从1开始，否则在最大流水上+1
            int seq = maxNo == null ? 1 : Integer.parseInt(maxNo.substring(prefix.length())) + 1;
            //拼接4位当日流水，如 PO202611300001
            order.setOrderNo(prefix + String.format("%04d", seq));
            try {
                //插入订单并回填主键
                purchaseOrderMapper.insert(order);
                //插入成功立即结束重试循环
                break;
            } catch (DuplicateKeyException e) {
                //单号被并发请求占用，重新取号重试
                if (i == 2) {
                    //3次均冲突则提示用户重试
                    throw new RuntimeException("订单单号生成失败，请重试");
                }
            }
        }
        //逐行插入订单明细
        for (PurchaseOrderItem item : order.getItems()) {
            //明细主键由数据库自增，忽略前端传入的主键
            item.setId(null);
            //回填所属订单ID
            item.setOrderId(order.getPurchaseOrderId());
            //新订单累计收货数量从0开始
            item.setReceivedQuantity(BigDecimal.ZERO);
            //创建时间由数据库默认值生成
            item.setCreateTime(null);
            //插入明细行
            purchaseOrderItemMapper.insert(item);
        }
        //返回生成的订单，便于前端提示与跳转
        return order;
    }

    /**
     * 提交订单审批（草稿 → 待审批）
     * @param purchaseOrderId 订单ID
     * @return 影响行数
     */
    @Override
    @Transactional
    public int submitOrder(Long purchaseOrderId) {
        //订单ID必传
        if (purchaseOrderId == null) {
            throw new RuntimeException("订单ID不能为空");
        }
        //查询数据库中的订单，用于状态与归属校验
        PurchaseOrder order = purchaseOrderMapper.selectById(purchaseOrderId);
        //订单不存在时直接报错
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        //仅草稿状态可提交审批
        if (!"DRAFT".equals(order.getStatus())) {
            throw new RuntimeException("仅草稿状态的订单可提交审批");
        }
        //数据权限：非管理员只能提交本人负责的订单
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与订单归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(order.getBuyerId())) {
            throw new RuntimeException("无权提交他人的订单");
        }
        //按供应商ID查询档案，用于供货资格复核
        Supplier supplier = supplierMapper.selectById(order.getSupplierId());
        //供应商不存在时提示重新选择
        if (supplier == null) {
            throw new RuntimeException("供应商不存在，请重新选择");
        }
        //只有合格供应商才能提交订单审批（驳回期间供应商可能已被暂停）
        if (!"QUALIFIED".equals(supplier.getSupplierStatus())) {
            throw new RuntimeException("当前供应商不是合格状态，不能提交审批");
        }
        //明细至少保留一行，避免空单进入审批
        Long itemCount = purchaseOrderItemMapper.selectCount(new LambdaQueryWrapper<PurchaseOrderItem>()
                //限定当前订单明细
                .eq(PurchaseOrderItem::getOrderId, purchaseOrderId));
        //明细为空时拦截提交
        if (itemCount == 0) {
            throw new RuntimeException("订单明细不能为空，请补充明细后提交");
        }
        //构造更新条件
        LambdaUpdateWrapper<PurchaseOrder> wrapper = new LambdaUpdateWrapper<>();
        //按主键定位订单
        wrapper.eq(PurchaseOrder::getPurchaseOrderId, purchaseOrderId);
        //附带草稿状态条件，避免并发下重复提交
        wrapper.eq(PurchaseOrder::getStatus, "DRAFT");
        //状态置为待审批
        wrapper.set(PurchaseOrder::getStatus, "PENDING_AUDIT");
        //审批状态重置为待审批（0）
        wrapper.set(PurchaseOrder::getAuditStatus, 0);
        //清空历史审批人，支持驳回后重新提交
        wrapper.set(PurchaseOrder::getAuditBy, null);
        //清空历史审批时间
        wrapper.set(PurchaseOrder::getAuditTime, null);
        //清空历史审批意见
        wrapper.set(PurchaseOrder::getAuditRemark, null);
        //执行更新，返回影响行数
        int rows = purchaseOrderMapper.update(null, wrapper);
        //影响行数为0说明状态已被他人变更
        if (rows == 0) {
            throw new RuntimeException("订单状态已变更，请刷新后重试");
        }
        //返回影响行数
        return rows;
    }

    /**
     * 审批订单（仅超级管理员，通过置待发货、驳回退回草稿）
     * @param order 审批参数（订单ID、审批结果、审批意见）
     * @return 影响行数
     */
    @Override
    @Transactional
    public int auditOrder(PurchaseOrder order) {
        //仅超级管理员可执行审批动作
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())) {
            throw new RuntimeException("仅超级管理员可审批订单");
        }
        //审批参数与订单ID必传
        if (order == null || order.getPurchaseOrderId() == null) {
            throw new RuntimeException("订单ID不能为空");
        }
        //审批结果只允许通过（1）或驳回（2）
        if (order.getAuditStatus() == null
                || (order.getAuditStatus() != 1 && order.getAuditStatus() != 2)) {
            throw new RuntimeException("审批结果不合法");
        }
        //查询数据库中的订单，用于状态校验
        PurchaseOrder old = purchaseOrderMapper.selectById(order.getPurchaseOrderId());
        //订单不存在时直接报错
        if (old == null) {
            throw new RuntimeException("订单不存在");
        }
        //仅待审批状态可执行审批
        if (!"PENDING_AUDIT".equals(old.getStatus())) {
            throw new RuntimeException("仅待审批状态的订单可审批");
        }
        //驳回时必须填写审批意见
        if (order.getAuditStatus() == 2 && !StringUtils.hasText(order.getAuditRemark())) {
            throw new RuntimeException("驳回时必须填写审批意见");
        }
        //构造更新条件
        LambdaUpdateWrapper<PurchaseOrder> wrapper = new LambdaUpdateWrapper<>();
        //按主键定位订单
        wrapper.eq(PurchaseOrder::getPurchaseOrderId, order.getPurchaseOrderId());
        //附带待审批状态条件，避免并发下重复审批
        wrapper.eq(PurchaseOrder::getStatus, "PENDING_AUDIT");
        //通过置为待发货，驳回退回草稿（可修改后重新提交）
        wrapper.set(PurchaseOrder::getStatus, order.getAuditStatus() == 1 ? "APPROVED" : "DRAFT");
        //写入审批结果
        wrapper.set(PurchaseOrder::getAuditStatus, order.getAuditStatus());
        //审批人固定为当前登录用户
        wrapper.set(PurchaseOrder::getAuditBy, SecurityUtils.getUserId());
        //写入审批时间
        wrapper.set(PurchaseOrder::getAuditTime, new Date());
        //写入审批意见（通过时可为空）
        wrapper.set(PurchaseOrder::getAuditRemark, StringUtils.hasText(order.getAuditRemark()) ? order.getAuditRemark().trim() : null);
        //执行更新，返回影响行数
        int rows = purchaseOrderMapper.update(null, wrapper);
        //影响行数为0说明状态已被他人变更
        if (rows == 0) {
            throw new RuntimeException("订单状态已变更，请刷新后重试");
        }
        //返回影响行数
        return rows;
    }

    /**
     * 取消订单（草稿/待审批 → 已取消，不可恢复）
     * @param order 取消参数（订单ID）
     * @return 影响行数
     */
    @Override
    @Transactional
    public int cancelOrder(PurchaseOrder order) {
        //取消参数与订单ID必传
        if (order == null || order.getPurchaseOrderId() == null) {
            throw new RuntimeException("订单ID不能为空");
        }
        //查询数据库中的订单，用于状态与归属校验
        PurchaseOrder old = purchaseOrderMapper.selectById(order.getPurchaseOrderId());
        //订单不存在时直接报错
        if (old == null) {
            throw new RuntimeException("订单不存在");
        }
        //仅草稿与待审批状态可取消（已审批订单只能关闭剩余）
        if (!"DRAFT".equals(old.getStatus()) && !"PENDING_AUDIT".equals(old.getStatus())) {
            throw new RuntimeException("仅未审批的订单可取消");
        }
        //数据权限：非管理员只能取消本人负责的订单
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与订单归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(old.getBuyerId())) {
            throw new RuntimeException("无权取消他人的订单");
        }
        //构造更新条件
        LambdaUpdateWrapper<PurchaseOrder> wrapper = new LambdaUpdateWrapper<>();
        //按主键定位订单
        wrapper.eq(PurchaseOrder::getPurchaseOrderId, order.getPurchaseOrderId());
        //附带草稿/待审批状态条件，避免并发下重复动作
        wrapper.in(PurchaseOrder::getStatus, "DRAFT", "PENDING_AUDIT");
        //状态置为已取消
        wrapper.set(PurchaseOrder::getStatus, "CANCELLED");
        //执行更新，返回影响行数
        int rows = purchaseOrderMapper.update(null, wrapper);
        //影响行数为0说明状态已被他人变更
        if (rows == 0) {
            throw new RuntimeException("订单状态已变更，请刷新后重试");
        }
        //返回影响行数
        return rows;
    }

    /**
     * 关闭订单剩余数量（待发货 → 已关闭，原因必填，关闭后不可再收货）
     * @param order 关闭参数（订单ID、关闭原因）
     * @return 影响行数
     */
    @Override
    @Transactional
    public int closeOrder(PurchaseOrder order) {
        //关闭参数与订单ID必传
        if (order == null || order.getPurchaseOrderId() == null) {
            throw new RuntimeException("订单ID不能为空");
        }
        //关闭原因必填，去掉首尾空格后校验
        if (!StringUtils.hasText(order.getCloseReason())) {
            throw new RuntimeException("关闭订单必须填写原因");
        }
        //查询数据库中的订单，用于状态与归属校验
        PurchaseOrder old = purchaseOrderMapper.selectById(order.getPurchaseOrderId());
        //订单不存在时直接报错
        if (old == null) {
            throw new RuntimeException("订单不存在");
        }
        //仅待发货与部分到货状态可关闭（草稿/待审批需走取消，已完成无需关闭）
        if (!"APPROVED".equals(old.getStatus()) && !"PARTIAL".equals(old.getStatus())) {
            throw new RuntimeException("仅待发货或部分到货的订单可关闭");
        }
        //数据权限：非管理员只能关闭本人负责的订单
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与订单归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(old.getBuyerId())) {
            throw new RuntimeException("无权关闭他人的订单");
        }
        //查询订单明细，用于判断是否仍有未收数量
        List<PurchaseOrderItem> items = purchaseOrderItemMapper.selectList(new LambdaQueryWrapper<PurchaseOrderItem>()
                .eq(PurchaseOrderItem::getOrderId, order.getPurchaseOrderId()));
        //标识是否仍有未收数量
        boolean hasUnreceived = false;
        //逐行比较订单数量与累计收货数量
        for (PurchaseOrderItem item : items) {
            //累计收货数量为空时按0处理
            BigDecimal received = item.getReceivedQuantity() == null ? BigDecimal.ZERO : item.getReceivedQuantity();
            //订单数量大于累计收货说明该行仍有未收数量
            if (item.getQuantity().compareTo(received) > 0) {
                hasUnreceived = true;
                break;
            }
        }
        //全部收齐的订单不需要关闭
        if (!hasUnreceived) {
            throw new RuntimeException("订单已收齐，无需关闭");
        }
        //构造更新条件
        LambdaUpdateWrapper<PurchaseOrder> wrapper = new LambdaUpdateWrapper<>();
        //按主键定位订单
        wrapper.eq(PurchaseOrder::getPurchaseOrderId, order.getPurchaseOrderId());
        //附带待发货/部分到货状态条件，避免并发下重复关闭
        wrapper.in(PurchaseOrder::getStatus, "APPROVED", "PARTIAL");
        //状态置为已关闭
        wrapper.set(PurchaseOrder::getStatus, "CLOSED");
        //写入关闭原因
        wrapper.set(PurchaseOrder::getCloseReason, order.getCloseReason().trim());
        //执行更新，返回影响行数
        int rows = purchaseOrderMapper.update(null, wrapper);
        //影响行数为0说明状态已被他人变更
        if (rows == 0) {
            throw new RuntimeException("订单状态已变更，请刷新后重试");
        }
        //返回影响行数
        return rows;
    }
}
