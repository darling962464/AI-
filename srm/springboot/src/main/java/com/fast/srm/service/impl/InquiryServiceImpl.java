package com.fast.srm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.Inquiry;
import com.fast.srm.domain.InquiryItem;
import com.fast.srm.domain.InquirySupplier;
import com.fast.srm.domain.Material;
import com.fast.srm.domain.PurchaseRequirement;
import com.fast.srm.domain.PurchaseRequirementItem;
import com.fast.srm.domain.Quotation;
import com.fast.srm.domain.QuotationItem;
import com.fast.srm.domain.Supplier;
import com.fast.srm.mapper.InquiryItemMapper;
import com.fast.srm.mapper.InquiryMapper;
import com.fast.srm.mapper.InquirySupplierMapper;
import com.fast.srm.mapper.MaterialMapper;
import com.fast.srm.mapper.PurchaseRequirementItemMapper;
import com.fast.srm.mapper.PurchaseRequirementMapper;
import com.fast.srm.mapper.QuotationItemMapper;
import com.fast.srm.mapper.QuotationMapper;
import com.fast.srm.mapper.SupplierMapper;
import com.fast.srm.service.IInquiryService;
import com.fast.system.constants.RoleIdConstants;
import com.fast.system.utils.SecurityUtils;
import jakarta.annotation.Resource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 询价单 service实现方法
 */
@Service
public class InquiryServiceImpl implements IInquiryService {
    @Resource
    private InquiryMapper inquiryMapper;

    @Resource
    private InquiryItemMapper inquiryItemMapper;

    @Resource
    private MaterialMapper materialMapper;

    @Resource
    private InquirySupplierMapper inquirySupplierMapper;

    @Resource
    private SupplierMapper supplierMapper;

    @Resource
    private PurchaseRequirementMapper purchaseRequirementMapper;

    @Resource
    private PurchaseRequirementItemMapper purchaseRequirementItemMapper;

    @Resource
    private QuotationMapper quotationMapper;

    @Resource
    private QuotationItemMapper quotationItemMapper;

    /**
     * 分页查询询价单列表（非管理员只返回本人负责的数据）
     * @param page 分页对象
     * @param query 查询参数
     * @return 分页结果
     */
    @Override
    public Page<Inquiry> selectInquiryList(Page<Inquiry> page, Inquiry query) {
        //数据权限：非管理员只查询本人负责的询价单
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())) {
            //把当前用户ID写入查询条件，由 SQL 按 buyer_id 过滤
            query.setBuyerScopeId(SecurityUtils.getUserId());
        }
        //执行分页查询并返回结果
        return inquiryMapper.selectInquiryList(page, query);
    }

    /**
     * 根据ID查询询价单详情（含明细）
     * @param inquiryId 询价单ID
     * @return 询价单
     */
    @Override
    public Inquiry selectInquiryById(Long inquiryId) {
        //按主键查询询价单（联表带出采购员姓名与来源申请单号）
        Inquiry inquiry = inquiryMapper.selectInquiryById(inquiryId);
        //记录不存在时直接报错，避免后续空指针
        if (inquiry == null) {
            throw new RuntimeException("询价单不存在");
        }
        //数据权限：非管理员只能查看本人负责的询价单
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与询价单归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(inquiry.getBuyerId())) {
            throw new RuntimeException("无权查看他人的询价单");
        }
        //构造明细查询条件
        LambdaQueryWrapper<InquiryItem> wrapper = new LambdaQueryWrapper<>();
        //限定当前询价单下的明细
        wrapper.eq(InquiryItem::getInquiryId, inquiryId);
        //按主键升序，保证展示顺序与录入顺序一致
        wrapper.orderByAsc(InquiryItem::getItemId);
        //查询明细并挂到询价单上
        inquiry.setItems(inquiryItemMapper.selectList(wrapper));
        //返回完整详情（主信息 + 明细）
        return inquiry;
    }

    /**
     * 新增询价单（系统生成单号，固定为草稿状态）
     * @param inquiry 询价单（含明细）
     * @return 影响行数
     */
    @Override
    @Transactional
    public int insertInquiry(Inquiry inquiry) {
        //校验询价标题必填
        if (!StringUtils.hasText(inquiry.getTitle())) {
            throw new RuntimeException("询价标题不能为空");
        }
        //校验报价截止时间必填
        if (inquiry.getDeadline() == null) {
            throw new RuntimeException("报价截止时间不能为空");
        }
        //校验报价截止时间必须晚于当前时间
        if (!inquiry.getDeadline().after(new Date())) {
            throw new RuntimeException("报价截止时间必须晚于当前时间");
        }
        //校验至少存在一条询价明细
        if (inquiry.getItems() == null || inquiry.getItems().isEmpty()) {
            throw new RuntimeException("询价明细不能为空");
        }
        //逐条校验明细并填充物料快照
        for (InquiryItem item : inquiry.getItems()) {
            //明细必须选择物料
            if (item.getMaterialId() == null) {
                throw new RuntimeException("询价明细的物料不能为空");
            }
            //按物料ID查询物料档案，用于校验与快照
            Material material = materialMapper.selectById(item.getMaterialId());
            //物料不存在时提示重新选择
            if (material == null) {
                throw new RuntimeException("物料不存在，请重新选择");
            }
            //询价数量必须大于0
            if (item.getQuantity() == null || item.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                throw new RuntimeException("询价数量必须大于 0");
            }
            //需求日期必填
            if (item.getDemandDate() == null) {
                throw new RuntimeException("需求日期不能为空");
            }
            //物料编码快照由后端填充，防止前端伪造
            item.setMaterialCode(material.getMaterialCode());
            //物料名称快照由后端填充
            item.setMaterialName(material.getMaterialName());
            //规格型号快照由后端填充
            item.setSpec(material.getSpec());
            //单位快照由后端填充
            item.setUnit(material.getUnit());
            //本期不支持来源采购申请，来源明细统一置空
            item.setRequirementItemId(null);
        }
        //标题去首尾空格后保存
        inquiry.setTitle(inquiry.getTitle().trim());
        //新询价单固定为草稿状态
        inquiry.setStatus("DRAFT");
        //采购员默认为当前登录用户，同时作为数据权限归属
        inquiry.setBuyerId(SecurityUtils.getUserId());
        //本期不支持来源采购申请，强制置空
        inquiry.setRequirementId(null);
        //单号前缀：RFQ+当天日期（yyyyMMdd）
        String prefix = "RFQ" + new SimpleDateFormat("yyyyMMdd").format(new Date());
        //影响行数，插入成功后赋值
        int rows = 0;
        //单号冲突时最多重试3次
        for (int i = 0; i < 3; i++) {
            //查询当天已存在的最大单号
            String maxNo = inquiryMapper.selectMaxInquiryNo(prefix);
            //无当天单号从1开始，否则在最大流水上+1
            int seq = maxNo == null ? 1 : Integer.parseInt(maxNo.substring(prefix.length())) + 1;
            //拼接4位当日流水，如 RFQ202611290001
            inquiry.setInquiryNo(prefix + String.format("%04d", seq));
            try {
                //插入主表，主键自动回填到 inquiryId
                rows = inquiryMapper.insert(inquiry);
                //插入成功立即结束重试循环
                break;
            } catch (DuplicateKeyException e) {
                //单号被并发请求占用，重新取号重试
                if (i == 2) {
                    //3次均冲突则提示用户重试
                    throw new RuntimeException("询价单号生成失败，请重试");
                }
            }
        }
        //逐条保存明细
        for (InquiryItem item : inquiry.getItems()) {
            //清空前端可能传入的明细主键，交由数据库自增
            item.setItemId(null);
            //关联主表回填的询价单ID
            item.setInquiryId(inquiry.getInquiryId());
            //插入明细
            inquiryItemMapper.insert(item);
        }
        //返回主表影响行数
        return rows;
    }

    /**
     * 修改询价单（仅草稿，明细覆盖式重建）
     * @param inquiry 询价单（含明细）
     * @return 影响行数
     */
    @Override
    @Transactional
    public int updateInquiry(Inquiry inquiry) {
        //询价单ID必传
        if (inquiry.getInquiryId() == null) {
            throw new RuntimeException("询价单ID不能为空");
        }
        //查询数据库中的原询价单，用于状态与归属校验
        Inquiry old = inquiryMapper.selectById(inquiry.getInquiryId());
        //原询价单不存在时直接报错
        if (old == null) {
            throw new RuntimeException("询价单不存在");
        }
        //仅草稿状态可编辑
        if (!"DRAFT".equals(old.getStatus())) {
            throw new RuntimeException("仅草稿状态的询价单可编辑");
        }
        //数据权限：非管理员只能修改本人负责的询价单
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与询价单归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(old.getBuyerId())) {
            throw new RuntimeException("无权修改他人的询价单");
        }
        //校验询价标题必填
        if (!StringUtils.hasText(inquiry.getTitle())) {
            throw new RuntimeException("询价标题不能为空");
        }
        //校验报价截止时间必填
        if (inquiry.getDeadline() == null) {
            throw new RuntimeException("报价截止时间不能为空");
        }
        //校验报价截止时间必须晚于当前时间
        if (!inquiry.getDeadline().after(new Date())) {
            throw new RuntimeException("报价截止时间必须晚于当前时间");
        }
        //校验至少存在一条询价明细
        if (inquiry.getItems() == null || inquiry.getItems().isEmpty()) {
            throw new RuntimeException("询价明细不能为空");
        }
        //逐条校验明细并刷新物料快照，规则与新增一致
        for (InquiryItem item : inquiry.getItems()) {
            //明细必须选择物料
            if (item.getMaterialId() == null) {
                throw new RuntimeException("询价明细的物料不能为空");
            }
            //按物料ID查询物料档案，用于校验与快照
            Material material = materialMapper.selectById(item.getMaterialId());
            //物料不存在时提示重新选择
            if (material == null) {
                throw new RuntimeException("物料不存在，请重新选择");
            }
            //询价数量必须大于0
            if (item.getQuantity() == null || item.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                throw new RuntimeException("询价数量必须大于 0");
            }
            //需求日期必填
            if (item.getDemandDate() == null) {
                throw new RuntimeException("需求日期不能为空");
            }
            //物料编码快照由后端刷新，与物料档案保持一致
            item.setMaterialCode(material.getMaterialCode());
            //物料名称快照由后端刷新
            item.setMaterialName(material.getMaterialName());
            //规格型号快照由后端刷新
            item.setSpec(material.getSpec());
            //单位快照由后端刷新
            item.setUnit(material.getUnit());
            //本期不支持来源采购申请，来源明细统一置空
            item.setRequirementItemId(null);
        }
        //构造更新对象，仅传允许修改的字段
        Inquiry update = new Inquiry();
        //按主键定位询价单
        update.setInquiryId(inquiry.getInquiryId());
        //更新询价标题（去首尾空格）
        update.setTitle(inquiry.getTitle().trim());
        //更新报价截止时间
        update.setDeadline(inquiry.getDeadline());
        //更新付款条件
        update.setPaymentTerms(inquiry.getPaymentTerms());
        //更新交货要求
        update.setDeliveryTerms(inquiry.getDeliveryTerms());
        //更新备注
        update.setRemark(inquiry.getRemark());
        //执行主表更新（单号、状态、采购员不参与更新）
        int rows = inquiryMapper.updateById(update);
        //构造旧明细删除条件
        LambdaQueryWrapper<InquiryItem> wrapper = new LambdaQueryWrapper<>();
        //限定当前询价单下的明细
        wrapper.eq(InquiryItem::getInquiryId, inquiry.getInquiryId());
        //删除旧明细，实现覆盖式重建
        inquiryItemMapper.delete(wrapper);
        //逐条插入新明细
        for (InquiryItem item : inquiry.getItems()) {
            //清空前端可能传入的明细主键，交由数据库自增
            item.setItemId(null);
            //关联当前询价单ID
            item.setInquiryId(inquiry.getInquiryId());
            //插入明细
            inquiryItemMapper.insert(item);
        }
        //返回主表影响行数
        return rows;
    }

    /**
     * 删除询价单（仅草稿，物理删除主表与明细）
     * @param inquiryIds 询价单ID数组
     * @return 影响行数
     */
    @Override
    @Transactional
    public int deleteInquiryByIds(Long[] inquiryIds) {
        //删除ID数组不能为空
        if (inquiryIds == null || inquiryIds.length == 0) {
            throw new RuntimeException("请选择要删除的询价单");
        }
        //批量查询待删除询价单，用于状态与归属校验
        List<Inquiry> list = inquiryMapper.selectBatchIds(Arrays.asList(inquiryIds));
        //逐条校验状态与数据权限，任一不满足则整体不删除
        for (Inquiry inquiry : list) {
            //仅草稿状态可删除
            if (!"DRAFT".equals(inquiry.getStatus())) {
                throw new RuntimeException("询价单 " + inquiry.getInquiryNo() + " 非草稿状态，不能删除");
            }
            //数据权限：非管理员只能删除本人负责的询价单
            if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                    //当前登录用户与询价单归属采购员不一致时拒绝
                    && !SecurityUtils.getUserId().equals(inquiry.getBuyerId())) {
                throw new RuntimeException("无权删除他人的询价单");
            }
        }
        //构造邀请记录删除条件
        LambdaQueryWrapper<InquirySupplier> inviteWrapper = new LambdaQueryWrapper<>();
        //限定要删除的询价单范围
        inviteWrapper.in(InquirySupplier::getInquiryId, Arrays.asList(inquiryIds));
        //先删除邀请记录，避免残留孤立数据
        inquirySupplierMapper.delete(inviteWrapper);
        //构造明细删除条件
        LambdaQueryWrapper<InquiryItem> wrapper = new LambdaQueryWrapper<>();
        //限定要删除的询价单范围
        wrapper.in(InquiryItem::getInquiryId, Arrays.asList(inquiryIds));
        //先删除明细，避免残留孤立数据
        inquiryItemMapper.delete(wrapper);
        //再物理删除主表并返回影响行数
        return inquiryMapper.deleteBatchIds(Arrays.asList(inquiryIds));
    }

    /**
     * 查询询价单的受邀供应商列表
     * @param inquiryId 询价单ID
     * @return 受邀供应商列表
     */
    @Override
    public List<InquirySupplier> selectInquirySupplierList(Long inquiryId) {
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
        //查询受邀供应商列表（联表带出供应商分级与最新状态）
        return inquirySupplierMapper.selectByInquiryId(inquiryId);
    }

    /**
     * 邀请供应商整单保存（仅草稿，覆盖式重建邀请名单）
     * @param inquiry 询价单（含受邀供应商列表与不足2家原因）
     * @return 影响行数
     */
    @Override
    @Transactional
    public int saveInquirySuppliers(Inquiry inquiry) {
        //询价单ID必传
        if (inquiry.getInquiryId() == null) {
            throw new RuntimeException("询价单ID不能为空");
        }
        //查询数据库中的原询价单，用于状态与归属校验
        Inquiry old = inquiryMapper.selectById(inquiry.getInquiryId());
        //原询价单不存在时直接报错
        if (old == null) {
            throw new RuntimeException("询价单不存在");
        }
        //仅草稿状态可维护邀请名单
        if (!"DRAFT".equals(old.getStatus())) {
            throw new RuntimeException("仅草稿状态的询价单可邀请供应商");
        }
        //数据权限：非管理员只能操作本人负责的询价单
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与询价单归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(old.getBuyerId())) {
            throw new RuntimeException("无权操作他人的询价单");
        }
        //受邀供应商列表不能为空
        if (inquiry.getSuppliers() == null || inquiry.getSuppliers().isEmpty()) {
            throw new RuntimeException("请至少邀请一家供应商");
        }
        //去重后的供应商ID集合，保持提交顺序
        Set<Long> supplierIds = new LinkedHashSet<>();
        //待插入的邀请记录，快照统一由后端按供应商档案填充
        List<InquirySupplier> rows = new ArrayList<>();
        //逐个校验供应商并组装邀请记录
        for (InquirySupplier supplier : inquiry.getSuppliers()) {
            //供应商ID必填
            if (supplier.getSupplierId() == null) {
                throw new RuntimeException("受邀供应商不能为空");
            }
            //同一供应商重复提交时只保留一条
            if (!supplierIds.add(supplier.getSupplierId())) {
                continue;
            }
            //按ID查询供应商档案，校验存在性与状态
            Supplier sup = supplierMapper.selectById(supplier.getSupplierId());
            //供应商不存在时提示重新选择
            if (sup == null) {
                throw new RuntimeException("受邀供应商不存在，请重新选择");
            }
            //只有合格状态的供应商可被邀请，暂停/淘汰/黑名单均拦截
            if (!"QUALIFIED".equals(sup.getSupplierStatus())) {
                throw new RuntimeException("供应商 " + sup.getSupplierName() + " 非合格状态，不可邀请");
            }
            //组装邀请记录，编码与名称快照由后端填充，防止前端伪造
            InquirySupplier row = new InquirySupplier();
            //关联当前询价单ID
            row.setInquiryId(inquiry.getInquiryId());
            //关联供应商ID
            row.setSupplierId(sup.getSupplierId());
            //供应商编码快照
            row.setSupplierCode(sup.getSupplierCode());
            //供应商名称快照
            row.setSupplierName(sup.getSupplierName());
            //新邀请记录默认未报价
            row.setQuoted(0);
            //加入待插入列表
            rows.add(row);
        }
        //邀请不足2家时必须填写原因
        if (rows.size() < 2 && !StringUtils.hasText(inquiry.getInviteRemark())) {
            throw new RuntimeException("邀请供应商不足 2 家，请填写原因");
        }
        //邀请原因去首尾空格，2家及以上时允许为空
        String inviteRemark = StringUtils.hasText(inquiry.getInviteRemark()) ? inquiry.getInviteRemark().trim() : null;
        //构造旧邀请记录删除条件
        LambdaQueryWrapper<InquirySupplier> wrapper = new LambdaQueryWrapper<>();
        //限定当前询价单下的邀请记录
        wrapper.eq(InquirySupplier::getInquiryId, inquiry.getInquiryId());
        //删除旧邀请记录，实现覆盖式重建
        inquirySupplierMapper.delete(wrapper);
        //逐条插入新的邀请记录
        for (InquirySupplier row : rows) {
            //清空前端可能传入的主键，交由数据库自增
            row.setInviteId(null);
            //插入邀请记录
            inquirySupplierMapper.insert(row);
        }
        //更新询价单的邀请原因字段（允许清空，显式 set 处理 null）
        LambdaUpdateWrapper<Inquiry> updateWrapper = new LambdaUpdateWrapper<>();
        //按主键定位询价单
        updateWrapper.eq(Inquiry::getInquiryId, inquiry.getInquiryId());
        //写入邀请原因
        updateWrapper.set(Inquiry::getInviteRemark, inviteRemark);
        //执行更新并返回影响行数
        return inquiryMapper.update(null, updateWrapper);
    }

    /**
     * 发布询价单（仅草稿，发布后进入报价中）
     * @param inquiryId 询价单ID
     * @return 影响行数
     */
    @Override
    public int publishInquiry(Long inquiryId) {
        //询价单ID必传
        if (inquiryId == null) {
            throw new RuntimeException("询价单ID不能为空");
        }
        //查询数据库中的询价单，用于状态与归属校验
        Inquiry old = inquiryMapper.selectById(inquiryId);
        //询价单不存在时直接报错
        if (old == null) {
            throw new RuntimeException("询价单不存在");
        }
        //仅草稿状态可发布
        if (!"DRAFT".equals(old.getStatus())) {
            throw new RuntimeException("仅草稿状态的询价单可发布");
        }
        //数据权限：非管理员只能发布本人负责的询价单
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与询价单归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(old.getBuyerId())) {
            throw new RuntimeException("无权发布他人的询价单");
        }
        //构造明细查询条件
        LambdaQueryWrapper<InquiryItem> itemWrapper = new LambdaQueryWrapper<>();
        //限定当前询价单下的明细
        itemWrapper.eq(InquiryItem::getInquiryId, inquiryId);
        //无明细的询价单不允许发布
        if (inquiryItemMapper.selectCount(itemWrapper) == 0) {
            throw new RuntimeException("询价明细不能为空");
        }
        //构造邀请记录查询条件
        LambdaQueryWrapper<InquirySupplier> inviteWrapper = new LambdaQueryWrapper<>();
        //限定当前询价单下的邀请记录
        inviteWrapper.eq(InquirySupplier::getInquiryId, inquiryId);
        //统计已邀请供应商数量
        long inviteCount = inquirySupplierMapper.selectCount(inviteWrapper);
        //未邀请供应商不允许发布
        if (inviteCount == 0) {
            throw new RuntimeException("请先邀请供应商再发布");
        }
        //邀请不足2家时必须已填写原因
        if (inviteCount < 2 && !StringUtils.hasText(old.getInviteRemark())) {
            throw new RuntimeException("邀请供应商不足 2 家，请先填写邀请原因");
        }
        //报价截止时间已过的不允许发布
        if (old.getDeadline() == null || !old.getDeadline().after(new Date())) {
            throw new RuntimeException("报价截止时间已过，请先修改截止时间");
        }
        //构造更新条件
        LambdaUpdateWrapper<Inquiry> wrapper = new LambdaUpdateWrapper<>();
        //按主键定位询价单
        wrapper.eq(Inquiry::getInquiryId, inquiryId);
        //附带草稿状态条件，避免并发下重复发布
        wrapper.eq(Inquiry::getStatus, "DRAFT");
        //状态置为报价中
        wrapper.set(Inquiry::getStatus, "QUOTING");
        //执行更新，返回影响行数
        int rows = inquiryMapper.update(null, wrapper);
        //影响行数为0说明状态已被他人变更
        if (rows == 0) {
            throw new RuntimeException("询价单状态已变更，请刷新后重试");
        }
        //返回影响行数
        return rows;
    }

    /**
     * 截止报价（仅报价中，截止后报价录入锁定）
     * @param inquiryId 询价单ID
     * @return 影响行数
     */
    @Override
    public int closeQuote(Long inquiryId) {
        //询价单ID必传
        if (inquiryId == null) {
            throw new RuntimeException("询价单ID不能为空");
        }
        //查询数据库中的询价单，用于状态与归属校验
        Inquiry old = inquiryMapper.selectById(inquiryId);
        //询价单不存在时直接报错
        if (old == null) {
            throw new RuntimeException("询价单不存在");
        }
        //仅报价中状态可截止
        if (!"QUOTING".equals(old.getStatus())) {
            throw new RuntimeException("仅报价中状态的询价单可截止报价");
        }
        //数据权限：非管理员只能截止本人负责的询价单
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与询价单归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(old.getBuyerId())) {
            throw new RuntimeException("无权截止他人的询价单");
        }
        //构造更新条件
        LambdaUpdateWrapper<Inquiry> wrapper = new LambdaUpdateWrapper<>();
        //按主键定位询价单
        wrapper.eq(Inquiry::getInquiryId, inquiryId);
        //附带报价中状态条件，避免并发下重复截止
        wrapper.eq(Inquiry::getStatus, "QUOTING");
        //状态置为已截止
        wrapper.set(Inquiry::getStatus, "CLOSED_QUOTE");
        //执行更新，返回影响行数
        int rows = inquiryMapper.update(null, wrapper);
        //影响行数为0说明状态已被他人变更
        if (rows == 0) {
            throw new RuntimeException("询价单状态已变更，请刷新后重试");
        }
        //返回影响行数
        return rows;
    }

    /**
     * 流标（仅已截止，须填写流标原因）
     * @param inquiry 询价单（含ID与流标原因）
     * @return 影响行数
     */
    @Override
    public int failInquiry(Inquiry inquiry) {
        //询价单ID必传
        if (inquiry == null || inquiry.getInquiryId() == null) {
            throw new RuntimeException("询价单ID不能为空");
        }
        //查询数据库中的询价单，用于状态与归属校验
        Inquiry old = inquiryMapper.selectById(inquiry.getInquiryId());
        //询价单不存在时直接报错
        if (old == null) {
            throw new RuntimeException("询价单不存在");
        }
        //仅已截止状态可流标
        if (!"CLOSED_QUOTE".equals(old.getStatus())) {
            throw new RuntimeException("仅已截止状态的询价单可流标");
        }
        //数据权限：非管理员只能操作本人负责的询价单
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与询价单归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(old.getBuyerId())) {
            throw new RuntimeException("无权操作他人的询价单");
        }
        //流标原因必填
        if (!StringUtils.hasText(inquiry.getFailReason())) {
            throw new RuntimeException("流标原因不能为空");
        }
        //构造更新条件
        LambdaUpdateWrapper<Inquiry> wrapper = new LambdaUpdateWrapper<>();
        //按主键定位询价单
        wrapper.eq(Inquiry::getInquiryId, inquiry.getInquiryId());
        //附带已截止状态条件，避免并发下重复流标
        wrapper.eq(Inquiry::getStatus, "CLOSED_QUOTE");
        //状态置为已流标
        wrapper.set(Inquiry::getStatus, "FAILED");
        //写入流标原因（去首尾空格）
        wrapper.set(Inquiry::getFailReason, inquiry.getFailReason().trim());
        //执行更新，返回影响行数
        int rows = inquiryMapper.update(null, wrapper);
        //影响行数为0说明状态已被他人变更
        if (rows == 0) {
            throw new RuntimeException("询价单状态已变更，请刷新后重试");
        }
        //返回影响行数
        return rows;
    }

    /**
     * 关闭询价单（仅草稿/报价中，须填写关闭原因）
     * @param inquiry 询价单（含ID与关闭原因）
     * @return 影响行数
     */
    @Override
    public int cancelInquiry(Inquiry inquiry) {
        //询价单ID必传
        if (inquiry == null || inquiry.getInquiryId() == null) {
            throw new RuntimeException("询价单ID不能为空");
        }
        //查询数据库中的询价单，用于状态与归属校验
        Inquiry old = inquiryMapper.selectById(inquiry.getInquiryId());
        //询价单不存在时直接报错
        if (old == null) {
            throw new RuntimeException("询价单不存在");
        }
        //仅草稿或报价中状态可关闭（流标/关闭不可恢复）
        if (!"DRAFT".equals(old.getStatus()) && !"QUOTING".equals(old.getStatus())) {
            throw new RuntimeException("仅草稿或报价中状态的询价单可关闭");
        }
        //数据权限：非管理员只能操作本人负责的询价单
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与询价单归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(old.getBuyerId())) {
            throw new RuntimeException("无权操作他人的询价单");
        }
        //关闭原因必填
        if (!StringUtils.hasText(inquiry.getCancelReason())) {
            throw new RuntimeException("关闭原因不能为空");
        }
        //构造更新条件
        LambdaUpdateWrapper<Inquiry> wrapper = new LambdaUpdateWrapper<>();
        //按主键定位询价单
        wrapper.eq(Inquiry::getInquiryId, inquiry.getInquiryId());
        //附带可关闭状态条件，避免并发下重复关闭
        wrapper.in(Inquiry::getStatus, "DRAFT", "QUOTING");
        //状态置为已关闭
        wrapper.set(Inquiry::getStatus, "CANCELLED");
        //写入关闭原因（去首尾空格）
        wrapper.set(Inquiry::getCancelReason, inquiry.getCancelReason().trim());
        //执行更新，返回影响行数
        int rows = inquiryMapper.update(null, wrapper);
        //影响行数为0说明状态已被他人变更
        if (rows == 0) {
            throw new RuntimeException("询价单状态已变更，请刷新后重试");
        }
        //返回影响行数
        return rows;
    }

    /**
     * 定标（仅已截止，整单选定一家中标供应商，须填写定标理由）
     * @param inquiry 询价单（含ID、中标供应商ID与定标理由）
     * @return 影响行数
     */
    @Override
    public int awardInquiry(Inquiry inquiry) {
        //询价单ID必传
        if (inquiry == null || inquiry.getInquiryId() == null) {
            throw new RuntimeException("询价单ID不能为空");
        }
        //中标供应商必传
        if (inquiry.getAwardSupplierId() == null) {
            throw new RuntimeException("请选择中标供应商");
        }
        //定标理由必填（定标结果需可审计复盘）
        if (!StringUtils.hasText(inquiry.getAwardReason())) {
            throw new RuntimeException("定标理由不能为空");
        }
        //查询数据库中的询价单，用于状态与归属校验
        Inquiry old = inquiryMapper.selectById(inquiry.getInquiryId());
        //询价单不存在时直接报错
        if (old == null) {
            throw new RuntimeException("询价单不存在");
        }
        //仅已截止状态可定标（草稿/报价中/流标/关闭均不可定标）
        if (!"CLOSED_QUOTE".equals(old.getStatus())) {
            throw new RuntimeException("仅已截止状态的询价单可定标");
        }
        //数据权限：非管理员只能定标本人负责的询价单
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与询价单归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(old.getBuyerId())) {
            throw new RuntimeException("无权定标他人的询价单");
        }
        //按询价单与供应商查询报价单（同一询价单同一供应商仅一份报价）
        Quotation quotation = quotationMapper.selectOne(new LambdaQueryWrapper<Quotation>()
                //限定当前询价单
                .eq(Quotation::getInquiryId, inquiry.getInquiryId())
                //限定中标供应商
                .eq(Quotation::getSupplierId, inquiry.getAwardSupplierId()));
        //定标供应商必须在报价名单内
        if (quotation == null) {
            throw new RuntimeException("该供应商未参与报价，不能定标");
        }
        //整单定标要求该供应商完成全部询价明细的报价
        Long itemCount = inquiryItemMapper.selectCount(new LambdaQueryWrapper<InquiryItem>()
                //限定当前询价单明细
                .eq(InquiryItem::getInquiryId, inquiry.getInquiryId()));
        Long quotedCount = quotationItemMapper.selectCount(new LambdaQueryWrapper<QuotationItem>()
                //限定中标供应商的报价明细
                .eq(QuotationItem::getQuotationId, quotation.getQuotationId()));
        //报价行数不足时拦截，避免出现未定价明细
        if (itemCount == null || quotedCount == null || quotedCount < itemCount) {
            throw new RuntimeException("该供应商未完成全部物料报价，不能定标");
        }
        //构造更新条件
        LambdaUpdateWrapper<Inquiry> wrapper = new LambdaUpdateWrapper<>();
        //按主键定位询价单
        wrapper.eq(Inquiry::getInquiryId, inquiry.getInquiryId());
        //附带已截止状态条件，避免并发下重复定标
        wrapper.eq(Inquiry::getStatus, "CLOSED_QUOTE");
        //状态置为已定标
        wrapper.set(Inquiry::getStatus, "AWARDED");
        //写入中标报价单与供应商快照（取自报价单，防止前端篡改）
        wrapper.set(Inquiry::getAwardQuotationId, quotation.getQuotationId());
        wrapper.set(Inquiry::getAwardSupplierId, quotation.getSupplierId());
        wrapper.set(Inquiry::getAwardSupplierCode, quotation.getSupplierCode());
        wrapper.set(Inquiry::getAwardSupplierName, quotation.getSupplierName());
        //中标金额取报价总额（含税）
        wrapper.set(Inquiry::getAwardTotalAmount, quotation.getTotalAmount() == null ? BigDecimal.ZERO : quotation.getTotalAmount());
        //写入定标理由（去首尾空格）
        wrapper.set(Inquiry::getAwardReason, inquiry.getAwardReason().trim());
        //记录定标时间
        wrapper.set(Inquiry::getAwardTime, new Date());
        //执行更新，返回影响行数
        int rows = inquiryMapper.update(null, wrapper);
        //影响行数为0说明状态已被他人变更
        if (rows == 0) {
            throw new RuntimeException("询价单状态已变更，请刷新后重试");
        }
        //返回影响行数
        return rows;
    }

    /**
     * 采购申请整单转询价（按申请明细全额生成询价草稿，申请置为已转询价）
     * @param inquiry 询价单（含来源申请ID与询价头信息）
     * @return 影响行数
     */
    @Override
    @Transactional
    public int convertInquiry(Inquiry inquiry) {
        //来源采购申请ID必传
        if (inquiry.getRequirementId() == null) {
            throw new RuntimeException("来源采购申请不能为空");
        }
        //校验询价标题必填
        if (!StringUtils.hasText(inquiry.getTitle())) {
            throw new RuntimeException("询价标题不能为空");
        }
        //校验报价截止时间必填
        if (inquiry.getDeadline() == null) {
            throw new RuntimeException("报价截止时间不能为空");
        }
        //校验报价截止时间必须晚于当前时间
        if (!inquiry.getDeadline().after(new Date())) {
            throw new RuntimeException("报价截止时间必须晚于当前时间");
        }
        //按主键查询来源采购申请
        PurchaseRequirement requirement = purchaseRequirementMapper.selectById(inquiry.getRequirementId());
        //申请不存在时提示重新选择
        if (requirement == null) {
            throw new RuntimeException("来源采购申请不存在");
        }
        //仅已通过且未转询价的申请可转询价（整单转一次）
        if (!"APPROVED".equals(requirement.getStatus())) {
            throw new RuntimeException("仅审批通过且未转询价的采购申请可转询价");
        }
        //数据权限：非管理员只能转本人负责的申请
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与申请归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(requirement.getBuyerId())) {
            throw new RuntimeException("无权转他人采购申请的询价");
        }
        //构造申请明细查询条件
        LambdaQueryWrapper<PurchaseRequirementItem> reqItemWrapper = new LambdaQueryWrapper<>();
        //限定当前申请单下的明细
        reqItemWrapper.eq(PurchaseRequirementItem::getRequirementId, inquiry.getRequirementId());
        //按明细主键升序，保持与申请单一致的展示顺序
        reqItemWrapper.orderByAsc(PurchaseRequirementItem::getItemId);
        //查询申请明细列表
        List<PurchaseRequirementItem> requirementItems = purchaseRequirementItemMapper.selectList(reqItemWrapper);
        //无明细的申请不允许转询价
        if (requirementItems.isEmpty()) {
            throw new RuntimeException("采购申请明细不能为空");
        }
        //按申请明细整单构造询价明细
        List<InquiryItem> convertItems = new ArrayList<>();
        //逐条复制申请明细，物料快照与数量全额带入
        for (PurchaseRequirementItem reqItem : requirementItems) {
            //创建询价明细
            InquiryItem item = new InquiryItem();
            //记录来源申请明细，保留行级追溯
            item.setRequirementItemId(reqItem.getItemId());
            //关联物料
            item.setMaterialId(reqItem.getMaterialId());
            //物料编码快照
            item.setMaterialCode(reqItem.getMaterialCode());
            //物料名称快照
            item.setMaterialName(reqItem.getMaterialName());
            //规格型号快照
            item.setSpec(reqItem.getSpec());
            //单位快照
            item.setUnit(reqItem.getUnit());
            //按申请数量全额转询价
            item.setQuantity(reqItem.getQuantity());
            //需求日期取申请明细
            item.setDemandDate(reqItem.getDemandDate());
            //备注取申请明细
            item.setRemark(reqItem.getRemark());
            //加入待保存明细列表
            convertItems.add(item);
        }
        //替换明细，整单转询价不接受前端挑选明细
        inquiry.setItems(convertItems);
        //标题去首尾空格后保存
        inquiry.setTitle(inquiry.getTitle().trim());
        //新询价单固定为草稿状态
        inquiry.setStatus("DRAFT");
        //询价单归属申请单的采购员，保持数据权限归属一致
        inquiry.setBuyerId(requirement.getBuyerId());
        //单号前缀：RFQ+当天日期（yyyyMMdd）
        String prefix = "RFQ" + new SimpleDateFormat("yyyyMMdd").format(new Date());
        //影响行数，插入成功后赋值
        int rows = 0;
        //单号冲突时最多重试3次
        for (int i = 0; i < 3; i++) {
            //查询当天已存在的最大单号
            String maxNo = inquiryMapper.selectMaxInquiryNo(prefix);
            //无当天单号从1开始，否则在最大流水上+1
            int seq = maxNo == null ? 1 : Integer.parseInt(maxNo.substring(prefix.length())) + 1;
            //拼接4位当日流水，如 RFQ202611290001
            inquiry.setInquiryNo(prefix + String.format("%04d", seq));
            try {
                //插入主表，主键自动回填到 inquiryId
                rows = inquiryMapper.insert(inquiry);
                //插入成功立即结束重试循环
                break;
            } catch (DuplicateKeyException e) {
                //单号被并发请求占用，重新取号重试
                if (i == 2) {
                    //3次均冲突则提示用户重试
                    throw new RuntimeException("询价单号生成失败，请重试");
                }
            }
        }
        //逐条保存明细
        for (InquiryItem item : inquiry.getItems()) {
            //清空前端可能传入的明细主键，交由数据库自增
            item.setItemId(null);
            //关联主表回填的询价单ID
            item.setInquiryId(inquiry.getInquiryId());
            //插入明细
            inquiryItemMapper.insert(item);
        }
        //构造申请状态更新条件
        LambdaUpdateWrapper<PurchaseRequirement> statusWrapper = new LambdaUpdateWrapper<>();
        //按主键定位申请单
        statusWrapper.eq(PurchaseRequirement::getRequirementId, requirement.getRequirementId());
        //附带已通过状态条件，避免并发下重复转询价
        statusWrapper.eq(PurchaseRequirement::getStatus, "APPROVED");
        //状态置为已转询价
        statusWrapper.set(PurchaseRequirement::getStatus, "CONVERTED");
        //执行状态更新，返回影响行数
        int statusRows = purchaseRequirementMapper.update(null, statusWrapper);
        //影响行数为0说明已被他人转询价
        if (statusRows == 0) {
            throw new RuntimeException("采购申请已转询价，请刷新后重试");
        }
        //返回主表影响行数
        return rows;
    }
}
