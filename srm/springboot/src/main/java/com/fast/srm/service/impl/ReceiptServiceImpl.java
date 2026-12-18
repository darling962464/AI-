package com.fast.srm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.PurchaseOrder;
import com.fast.srm.domain.PurchaseOrderItem;
import com.fast.srm.domain.Receipt;
import com.fast.srm.domain.ReceiptItem;
import com.fast.srm.mapper.PurchaseOrderItemMapper;
import com.fast.srm.mapper.PurchaseOrderMapper;
import com.fast.srm.mapper.ReceiptItemMapper;
import com.fast.srm.mapper.ReceiptMapper;
import com.fast.srm.service.IReceiptService;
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
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 收货单 service实现方法
 */
@Service
public class ReceiptServiceImpl implements IReceiptService {
    @Resource
    private ReceiptMapper receiptMapper;

    @Resource
    private ReceiptItemMapper receiptItemMapper;

    @Resource
    private PurchaseOrderMapper purchaseOrderMapper;

    @Resource
    private PurchaseOrderItemMapper purchaseOrderItemMapper;

    /**
     * 分页查询收货单列表（非管理员只返回本人负责的数据）
     * @param page 分页对象
     * @param query 查询参数
     * @return 分页结果
     */
    @Override
    public Page<Receipt> selectReceiptList(Page<Receipt> page, Receipt query) {
        //数据权限：非管理员只查询本人负责的收货单
        if (!isAdmin()) {
            //把当前用户ID写入查询条件，由 SQL 按 buyer_id 过滤
            query.setBuyerScopeId(SecurityUtils.getUserId());
        }
        //执行分页查询并返回结果
        return receiptMapper.selectReceiptList(page, query);
    }

    /**
     * 根据ID查询收货单详情（含明细）
     * @param receiptId 收货单ID
     * @return 收货单
     */
    @Override
    public Receipt selectReceiptById(Long receiptId) {
        //按主键查询（联表带出采购员姓名）
        Receipt receipt = receiptMapper.selectReceiptById(receiptId);
        //收货单不存在时直接报错，避免后续空指针
        if (receipt == null) {
            throw new RuntimeException("收货单不存在");
        }
        //数据权限：非管理员只能查看本人负责的收货单
        if (!isAdmin() && !SecurityUtils.getUserId().equals(receipt.getBuyerId())) {
            throw new RuntimeException("无权查看他人的收货单");
        }
        //按收货单ID查询明细，按主键升序保证展示顺序稳定
        List<ReceiptItem> items = receiptItemMapper.selectList(new LambdaQueryWrapper<ReceiptItem>()
                .eq(ReceiptItem::getReceiptId, receiptId)
                .orderByAsc(ReceiptItem::getId));
        //把明细挂到主表上返回
        receipt.setItems(items);
        //返回收货单详情
        return receipt;
    }

    /**
     * 查询可收货订单列表（已审批未完结且存在未收齐明细）
     * @return 订单列表
     */
    @Override
    public List<PurchaseOrder> selectReceivableOrderList() {
        //数据权限：非管理员只查询本人负责的订单
        Long buyerScopeId = isAdmin() ? null : SecurityUtils.getUserId();
        //返回可收货订单
        return receiptMapper.selectReceivableOrderList(buyerScopeId);
    }

    /**
     * 查询收货来源订单（订单头 + 明细行）
     * @param orderId 订单ID
     * @return 采购订单
     */
    @Override
    public PurchaseOrder selectReceiptSourceOrder(Long orderId) {
        //订单ID必传
        if (orderId == null) {
            throw new RuntimeException("订单ID不能为空");
        }
        //按主键查询订单，用于状态与归属校验
        PurchaseOrder order = purchaseOrderMapper.selectById(orderId);
        //订单不存在时直接报错
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        //数据权限：非管理员只能对本人负责的订单登记收货
        if (!isAdmin() && !SecurityUtils.getUserId().equals(order.getBuyerId())) {
            throw new RuntimeException("无权为他人的订单登记收货");
        }
        //仅已审批且未完结的订单可登记收货
        if (!"APPROVED".equals(order.getStatus()) && !"PARTIAL".equals(order.getStatus())) {
            throw new RuntimeException("仅已审批且未完结的订单可登记收货");
        }
        //按订单ID查询明细
        List<PurchaseOrderItem> items = purchaseOrderItemMapper.selectList(new LambdaQueryWrapper<PurchaseOrderItem>()
                .eq(PurchaseOrderItem::getOrderId, orderId)
                .orderByAsc(PurchaseOrderItem::getId));
        //把明细挂到订单上返回（剩余未收数量由前端按订单数量减累计收货展示）
        order.setItems(items);
        //返回订单与明细
        return order;
    }

    /**
     * 新增收货单（保存即生效，回写订单累计收货数量与状态）
     * @param receipt 收货单（含明细）
     * @return 影响行数
     */
    @Override
    @Transactional
    public int insertReceipt(Receipt receipt) {
        //订单必选
        if (receipt == null || receipt.getOrderId() == null) {
            throw new RuntimeException("请选择收货订单");
        }
        //按订单ID查询数据库中的订单，用于状态与归属校验
        PurchaseOrder order = purchaseOrderMapper.selectById(receipt.getOrderId());
        //订单不存在时直接报错
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        //仅已审批且未完结的订单可登记收货
        if (!"APPROVED".equals(order.getStatus()) && !"PARTIAL".equals(order.getStatus())) {
            throw new RuntimeException("仅已审批且未完结的订单可登记收货");
        }
        //数据权限：非管理员只能对本人负责的订单登记收货
        if (!isAdmin() && !SecurityUtils.getUserId().equals(order.getBuyerId())) {
            throw new RuntimeException("无权为他人的订单登记收货");
        }
        //到货日期必填
        if (receipt.getReceiveDate() == null) {
            throw new RuntimeException("请选择到货日期");
        }
        //明细至少保留一行
        if (receipt.getItems() == null || receipt.getItems().isEmpty()) {
            throw new RuntimeException("请填写收货明细");
        }
        //查询订单明细，按明细ID建映射用于校验与快照
        List<PurchaseOrderItem> orderItems = purchaseOrderItemMapper.selectList(new LambdaQueryWrapper<PurchaseOrderItem>()
                .eq(PurchaseOrderItem::getOrderId, order.getPurchaseOrderId()));
        Map<Long, PurchaseOrderItem> orderItemMap = new HashMap<>();
        for (PurchaseOrderItem orderItem : orderItems) {
            orderItemMap.put(orderItem.getId(), orderItem);
        }
        //同一订单行不允许重复收货，避免合计超收
        Set<Long> receivedOrderItemIds = new HashSet<>();
        //逐行校验明细并生成快照
        for (ReceiptItem item : receipt.getItems()) {
            //订单明细ID必传
            if (item.getOrderItemId() == null) {
                throw new RuntimeException("收货明细缺少订单行");
            }
            //同一订单行出现多行时拦截
            if (!receivedOrderItemIds.add(item.getOrderItemId())) {
                throw new RuntimeException("同一物料存在多行收货明细，请合并后提交");
            }
            //订单行必须属于当前订单
            PurchaseOrderItem orderItem = orderItemMap.get(item.getOrderItemId());
            if (orderItem == null) {
                throw new RuntimeException("收货明细与订单不匹配，请刷新后重试");
            }
            //累计收货为空时按0处理
            BigDecimal received = orderItem.getReceivedQuantity() == null ? BigDecimal.ZERO : orderItem.getReceivedQuantity();
            //可收数量 = 订单数量 - 累计收货数量
            BigDecimal available = orderItem.getQuantity().subtract(received);
            //该行已全部收货时拦截
            if (available.compareTo(BigDecimal.ZERO) <= 0) {
                throw new RuntimeException("物料[" + orderItem.getMaterialName() + "]已全部收货");
            }
            //整单收货：本次实收数量取剩余未收数量，不取前端传值
            item.setQuantity(available);
            //写入物料与价格快照，避免物料改名改价影响历史收货单
            item.setMaterialId(orderItem.getMaterialId());
            item.setMaterialCode(orderItem.getMaterialCode());
            item.setMaterialName(orderItem.getMaterialName());
            item.setSpec(orderItem.getSpec());
            item.setUnit(orderItem.getUnit());
            item.setPrice(orderItem.getPrice());
            item.setTaxRate(orderItem.getTaxRate());
            //行含税金额 = 数量 × 含税单价，四舍五入保留2位
            item.setAmount(item.getQuantity().multiply(orderItem.getPrice()).setScale(2, RoundingMode.HALF_UP));
        }
        //新建收货单主键由数据库自增，忽略前端传入的主键
        receipt.setReceiptId(null);
        //写入订单号与供应商快照
        receipt.setOrderNo(order.getOrderNo());
        receipt.setSupplierId(order.getSupplierId());
        receipt.setSupplierCode(order.getSupplierCode());
        receipt.setSupplierName(order.getSupplierName());
        //采购员取订单归属，同时作为数据权限归属
        receipt.setBuyerId(order.getBuyerId());
        //去除首尾空格，空串按未填写处理
        receipt.setDeliveryNo(StringUtils.hasText(receipt.getDeliveryNo()) ? receipt.getDeliveryNo().trim() : null);
        receipt.setRemark(StringUtils.hasText(receipt.getRemark()) ? receipt.getRemark().trim() : null);
        //创建时间由数据库默认值生成
        receipt.setCreateTime(null);
        //单号前缀：GR+当天日期（yyyyMMdd）
        String prefix = "GR" + new SimpleDateFormat("yyyyMMdd").format(new Date());
        //影响行数，插入成功后赋值
        int rows = 0;
        //单号冲突时最多重试3次
        for (int i = 0; i < 3; i++) {
            //查询当天已存在的最大单号
            String maxNo = receiptMapper.selectMaxReceiptNo(prefix);
            //无当天单号从1开始，否则在最大流水上+1
            int seq = maxNo == null ? 1 : Integer.parseInt(maxNo.substring(prefix.length())) + 1;
            //拼接4位当日流水，如 GR202611300001
            receipt.setReceiptNo(prefix + String.format("%04d", seq));
            try {
                //插入主表，主键自动回填到 receiptId
                rows = receiptMapper.insert(receipt);
                //插入成功立即结束重试循环
                break;
            } catch (DuplicateKeyException e) {
                //单号被并发请求占用，重新取号重试
                if (i == 2) {
                    //3次均冲突则提示用户重试
                    throw new RuntimeException("收货单号生成失败，请重试");
                }
            }
        }
        //逐行插入收货明细
        for (ReceiptItem item : receipt.getItems()) {
            //明细主键由数据库自增，忽略前端传入的主键
            item.setId(null);
            //回填所属收货单ID
            item.setReceiptId(receipt.getReceiptId());
            //批次号去除首尾空格，空串按未填写处理
            item.setBatchNo(StringUtils.hasText(item.getBatchNo()) ? item.getBatchNo().trim() : null);
            //新收货明细累计已退数量从0开始
            item.setReturnedQuantity(BigDecimal.ZERO);
            //创建时间由数据库默认值生成
            item.setCreateTime(null);
            //插入明细行
            receiptItemMapper.insert(item);
        }
        //回写订单明细累计收货数量（整单收货后累计数量即为订单数量）
        for (ReceiptItem item : receipt.getItems()) {
            //取出对应订单行，回写其订单数量作为累计收货
            PurchaseOrderItem orderItem = orderItemMap.get(item.getOrderItemId());
            //只更新主键与累计收货字段，其余字段不传避免误改
            PurchaseOrderItem update = new PurchaseOrderItem();
            update.setId(item.getOrderItemId());
            update.setReceivedQuantity(orderItem.getQuantity());
            //执行更新
            purchaseOrderItemMapper.updateById(update);
        }
        //重查订单明细，判断是否全部收齐
        List<PurchaseOrderItem> latestItems = purchaseOrderItemMapper.selectList(new LambdaQueryWrapper<PurchaseOrderItem>()
                .eq(PurchaseOrderItem::getOrderId, order.getPurchaseOrderId()));
        //默认视为已收齐
        boolean allReceived = true;
        for (PurchaseOrderItem orderItem : latestItems) {
            //累计收货为空时按0处理
            BigDecimal received = orderItem.getReceivedQuantity() == null ? BigDecimal.ZERO : orderItem.getReceivedQuantity();
            //存在未收齐的明细则置为部分到货
            if (received.compareTo(orderItem.getQuantity()) < 0) {
                allReceived = false;
                break;
            }
        }
        //构造订单状态更新条件
        LambdaUpdateWrapper<PurchaseOrder> wrapper = new LambdaUpdateWrapper<>();
        //按主键定位订单
        wrapper.eq(PurchaseOrder::getPurchaseOrderId, order.getPurchaseOrderId());
        //附带待发货/部分到货状态条件，避免并发下重复流转
        wrapper.in(PurchaseOrder::getStatus, "APPROVED", "PARTIAL");
        //全部收齐置为已完成，否则置为部分到货
        wrapper.set(PurchaseOrder::getStatus, allReceived ? "COMPLETED" : "PARTIAL");
        //执行更新，返回影响行数
        int orderRows = purchaseOrderMapper.update(null, wrapper);
        //影响行数为0说明订单状态已被他人变更
        if (orderRows == 0) {
            throw new RuntimeException("订单状态已变更，请刷新后重试");
        }
        //返回主表影响行数
        return rows;
    }

    /**
     * 当前登录用户是否超级管理员
     * @return true 管理员
     */
    private boolean isAdmin() {
        return RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId());
    }
}
