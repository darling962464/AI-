package com.fast.srm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.Material;
import com.fast.srm.domain.PurchaseRequirement;
import com.fast.srm.domain.PurchaseRequirementItem;
import com.fast.srm.mapper.MaterialMapper;
import com.fast.srm.mapper.PurchaseRequirementItemMapper;
import com.fast.srm.mapper.PurchaseRequirementMapper;
import com.fast.srm.service.IPurchaseRequirementService;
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
import java.util.Arrays;
import java.util.Date;
import java.util.List;

/**
 * 采购申请 service实现方法
 */
@Service
public class PurchaseRequirementServiceImpl implements IPurchaseRequirementService {
    @Resource
    private PurchaseRequirementMapper purchaseRequirementMapper;

    @Resource
    private PurchaseRequirementItemMapper purchaseRequirementItemMapper;

    @Resource
    private MaterialMapper materialMapper;

    /**
     * 分页查询采购申请列表（非管理员只返回本人负责的数据）
     * @param page 分页对象
     * @param query 查询参数
     * @return 分页结果
     */
    @Override
    public Page<PurchaseRequirement> selectRequirementList(Page<PurchaseRequirement> page, PurchaseRequirement query) {
        //数据权限：非管理员只查询本人负责的采购申请
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())) {
            //把当前用户ID写入查询条件，由 SQL 按 buyer_id 过滤
            query.setBuyerScopeId(SecurityUtils.getUserId());
        }
        //执行分页查询并返回结果
        return purchaseRequirementMapper.selectRequirementList(page, query);
    }

    /**
     * 根据ID查询采购申请详情（含明细）
     * @param requirementId 采购申请ID
     * @return 采购申请
     */
    @Override
    public PurchaseRequirement selectRequirementById(Long requirementId) {
        //按主键查询采购申请（联表带出采购员姓名）
        PurchaseRequirement requirement = purchaseRequirementMapper.selectRequirementById(requirementId);
        //记录不存在时直接报错，避免后续空指针
        if (requirement == null) {
            throw new RuntimeException("采购申请不存在");
        }
        //数据权限：非管理员只能查看本人负责的采购申请
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与申请归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(requirement.getBuyerId())) {
            throw new RuntimeException("无权查看他人的采购申请");
        }
        //构造明细查询条件
        LambdaQueryWrapper<PurchaseRequirementItem> wrapper = new LambdaQueryWrapper<>();
        //限定当前申请单下的明细
        wrapper.eq(PurchaseRequirementItem::getRequirementId, requirementId);
        //按主键升序，保证展示顺序与录入顺序一致
        wrapper.orderByAsc(PurchaseRequirementItem::getItemId);
        //查询明细并挂到申请单上
        requirement.setItems(purchaseRequirementItemMapper.selectList(wrapper));
        //返回完整详情（主信息 + 明细）
        return requirement;
    }

    /**
     * 新增采购申请（系统生成单号，金额由后端计算）
     * @param requirement 采购申请（含明细）
     * @return 影响行数
     */
    @Override
    @Transactional
    public int insertRequirement(PurchaseRequirement requirement) {
        //校验申请部门必填
        if (!StringUtils.hasText(requirement.getApplyDept())) {
            throw new RuntimeException("申请部门不能为空");
        }
        //校验至少存在一条申请明细
        if (requirement.getItems() == null || requirement.getItems().isEmpty()) {
            throw new RuntimeException("采购申请明细不能为空");
        }
        //预估总金额累加器，初始为0
        BigDecimal totalAmount = BigDecimal.ZERO;
        //逐条校验明细并计算金额
        for (PurchaseRequirementItem item : requirement.getItems()) {
            //明细必须选择物料
            if (item.getMaterialId() == null) {
                throw new RuntimeException("申请明细的物料不能为空");
            }
            //按物料ID查询物料档案，用于校验与快照
            Material material = materialMapper.selectById(item.getMaterialId());
            //物料不存在时提示重新选择
            if (material == null) {
                throw new RuntimeException("物料不存在，请重新选择");
            }
            //申请数量必须大于0
            if (item.getQuantity() == null || item.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                throw new RuntimeException("申请数量必须大于 0");
            }
            //需求日期必填
            if (item.getDemandDate() == null) {
                throw new RuntimeException("需求日期不能为空");
            }
            //预估单价必填且不能为负数
            if (item.getEstPrice() == null || item.getEstPrice().compareTo(BigDecimal.ZERO) < 0) {
                throw new RuntimeException("预估单价不能为负数");
            }
            //物料编码快照由后端填充，防止前端伪造
            item.setMaterialCode(material.getMaterialCode());
            //物料名称快照由后端填充
            item.setMaterialName(material.getMaterialName());
            //规格型号快照由后端填充
            item.setSpec(material.getSpec());
            //单位快照由后端填充
            item.setUnit(material.getUnit());
            //已转询价数量初始为0
            item.setConvertedQuantity(BigDecimal.ZERO);
            //行金额：数量×预估单价，四舍五入保留2位
            item.setAmount(item.getQuantity().multiply(item.getEstPrice()).setScale(2, RoundingMode.HALF_UP));
            //行金额累加到总金额
            totalAmount = totalAmount.add(item.getAmount());
        }
        //主表金额取明细汇总值，忽略前端传值
        requirement.setTotalAmount(totalAmount);
        //新申请固定为草稿状态
        requirement.setStatus("DRAFT");
        //审批状态初始为待审批（0）
        requirement.setAuditStatus(0);
        //采购员默认为当前登录用户，同时作为数据权限归属
        requirement.setBuyerId(SecurityUtils.getUserId());
        //单号前缀：PR+当天日期（yyyyMMdd）
        String prefix = "PR" + new SimpleDateFormat("yyyyMMdd").format(new Date());
        //影响行数，插入成功后赋值
        int rows = 0;
        //单号冲突时最多重试3次
        for (int i = 0; i < 3; i++) {
            //查询当天已存在的最大单号
            String maxNo = purchaseRequirementMapper.selectMaxRequirementNo(prefix);
            //无当天单号从1开始，否则在最大流水上+1
            int seq = maxNo == null ? 1 : Integer.parseInt(maxNo.substring(prefix.length())) + 1;
            //拼接4位当日流水，如 PR202611290001
            requirement.setRequirementNo(prefix + String.format("%04d", seq));
            try {
                //插入主表，主键自动回填到 requirementId
                rows = purchaseRequirementMapper.insert(requirement);
                //插入成功立即结束重试循环
                break;
            } catch (DuplicateKeyException e) {
                //单号被并发请求占用，重新取号重试
                if (i == 2) {
                    //3次均冲突则提示用户重试
                    throw new RuntimeException("申请单号生成失败，请重试");
                }
            }
        }
        //逐条保存明细
        for (PurchaseRequirementItem item : requirement.getItems()) {
            //清空前端可能传入的明细主键，交由数据库自增
            item.setItemId(null);
            //关联主表回填的申请单ID
            item.setRequirementId(requirement.getRequirementId());
            //插入明细
            purchaseRequirementItemMapper.insert(item);
        }
        //返回主表影响行数
        return rows;
    }

    /**
     * 修改采购申请（仅草稿，明细覆盖式重建）
     * @param requirement 采购申请（含明细）
     * @return 影响行数
     */
    @Override
    @Transactional
    public int updateRequirement(PurchaseRequirement requirement) {
        //申请ID必传
        if (requirement.getRequirementId() == null) {
            throw new RuntimeException("采购申请ID不能为空");
        }
        //查询数据库中的原申请，用于状态与归属校验
        PurchaseRequirement old = purchaseRequirementMapper.selectById(requirement.getRequirementId());
        //原申请不存在时直接报错
        if (old == null) {
            throw new RuntimeException("采购申请不存在");
        }
        //仅草稿状态可编辑
        if (!"DRAFT".equals(old.getStatus())) {
            throw new RuntimeException("仅草稿状态的采购申请可编辑");
        }
        //数据权限：非管理员只能修改本人负责的采购申请
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与申请归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(old.getBuyerId())) {
            throw new RuntimeException("无权修改他人的采购申请");
        }
        //校验申请部门必填
        if (!StringUtils.hasText(requirement.getApplyDept())) {
            throw new RuntimeException("申请部门不能为空");
        }
        //校验至少存在一条申请明细
        if (requirement.getItems() == null || requirement.getItems().isEmpty()) {
            throw new RuntimeException("采购申请明细不能为空");
        }
        //预估总金额累加器，初始为0
        BigDecimal totalAmount = BigDecimal.ZERO;
        //逐条校验明细并重算金额，规则与新增一致
        for (PurchaseRequirementItem item : requirement.getItems()) {
            //明细必须选择物料
            if (item.getMaterialId() == null) {
                throw new RuntimeException("申请明细的物料不能为空");
            }
            //按物料ID查询物料档案，用于校验与快照
            Material material = materialMapper.selectById(item.getMaterialId());
            //物料不存在时提示重新选择
            if (material == null) {
                throw new RuntimeException("物料不存在，请重新选择");
            }
            //申请数量必须大于0
            if (item.getQuantity() == null || item.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                throw new RuntimeException("申请数量必须大于 0");
            }
            //需求日期必填
            if (item.getDemandDate() == null) {
                throw new RuntimeException("需求日期不能为空");
            }
            //预估单价必填且不能为负数
            if (item.getEstPrice() == null || item.getEstPrice().compareTo(BigDecimal.ZERO) < 0) {
                throw new RuntimeException("预估单价不能为负数");
            }
            //物料编码快照由后端刷新，与物料档案保持一致
            item.setMaterialCode(material.getMaterialCode());
            //物料名称快照由后端刷新
            item.setMaterialName(material.getMaterialName());
            //规格型号快照由后端刷新
            item.setSpec(material.getSpec());
            //单位快照由后端刷新
            item.setUnit(material.getUnit());
            //草稿阶段已转询价数量保持为0
            item.setConvertedQuantity(BigDecimal.ZERO);
            //行金额：数量×预估单价，四舍五入保留2位
            item.setAmount(item.getQuantity().multiply(item.getEstPrice()).setScale(2, RoundingMode.HALF_UP));
            //行金额累加到总金额
            totalAmount = totalAmount.add(item.getAmount());
        }
        //构造更新对象，仅传允许修改的字段
        PurchaseRequirement update = new PurchaseRequirement();
        //按主键定位申请单
        update.setRequirementId(requirement.getRequirementId());
        //更新申请部门
        update.setApplyDept(requirement.getApplyDept());
        //更新明细汇总后的总金额
        update.setTotalAmount(totalAmount);
        //更新备注
        update.setRemark(requirement.getRemark());
        //执行主表更新（单号、状态、采购员不参与更新）
        int rows = purchaseRequirementMapper.updateById(update);
        //构造旧明细删除条件
        LambdaQueryWrapper<PurchaseRequirementItem> wrapper = new LambdaQueryWrapper<>();
        //限定当前申请单下的明细
        wrapper.eq(PurchaseRequirementItem::getRequirementId, requirement.getRequirementId());
        //删除旧明细，实现覆盖式重建
        purchaseRequirementItemMapper.delete(wrapper);
        //逐条插入新明细
        for (PurchaseRequirementItem item : requirement.getItems()) {
            //清空前端可能传入的明细主键，交由数据库自增
            item.setItemId(null);
            //关联当前申请单ID
            item.setRequirementId(requirement.getRequirementId());
            //插入明细
            purchaseRequirementItemMapper.insert(item);
        }
        //返回主表影响行数
        return rows;
    }

    /**
     * 删除采购申请（仅草稿，物理删除主表与明细）
     * @param requirementIds 采购申请ID数组
     * @return 影响行数
     */
    @Override
    @Transactional
    public int deleteRequirementByIds(Long[] requirementIds) {
        //删除ID数组不能为空
        if (requirementIds == null || requirementIds.length == 0) {
            throw new RuntimeException("请选择要删除的采购申请");
        }
        //批量查询待删除申请，用于状态与归属校验
        List<PurchaseRequirement> list = purchaseRequirementMapper.selectBatchIds(Arrays.asList(requirementIds));
        //逐条校验状态与数据权限，任一不满足则整体不删除
        for (PurchaseRequirement requirement : list) {
            //仅草稿状态可删除
            if (!"DRAFT".equals(requirement.getStatus())) {
                throw new RuntimeException("采购申请 " + requirement.getRequirementNo() + " 非草稿状态，不能删除");
            }
            //数据权限：非管理员只能删除本人负责的采购申请
            if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                    //当前登录用户与申请归属采购员不一致时拒绝
                    && !SecurityUtils.getUserId().equals(requirement.getBuyerId())) {
                throw new RuntimeException("无权删除他人的采购申请");
            }
        }
        //构造明细删除条件
        LambdaQueryWrapper<PurchaseRequirementItem> wrapper = new LambdaQueryWrapper<>();
        //限定要删除的申请单范围
        wrapper.in(PurchaseRequirementItem::getRequirementId, Arrays.asList(requirementIds));
        //先删除明细，避免残留孤立数据
        purchaseRequirementItemMapper.delete(wrapper);
        //再物理删除主表并返回影响行数
        return purchaseRequirementMapper.deleteBatchIds(Arrays.asList(requirementIds));
    }

    /**
     * 提交审批（仅草稿，状态置为待审批并清空历史审批记录）
     * @param requirementId 采购申请ID
     * @return 影响行数
     */
    @Override
    public int submitRequirement(Long requirementId) {
        //申请ID必传
        if (requirementId == null) {
            throw new RuntimeException("采购申请ID不能为空");
        }
        //查询数据库中的申请，用于状态与归属校验
        PurchaseRequirement requirement = purchaseRequirementMapper.selectById(requirementId);
        //申请不存在时直接报错
        if (requirement == null) {
            throw new RuntimeException("采购申请不存在");
        }
        //仅草稿状态可提交审批
        if (!"DRAFT".equals(requirement.getStatus())) {
            throw new RuntimeException("仅草稿状态的采购申请可提交审批");
        }
        //数据权限：非管理员只能提交本人负责的采购申请
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与申请归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(requirement.getBuyerId())) {
            throw new RuntimeException("无权提交他人的采购申请");
        }
        //构造明细查询条件
        LambdaQueryWrapper<PurchaseRequirementItem> itemWrapper = new LambdaQueryWrapper<>();
        //限定当前申请单下的明细
        itemWrapper.eq(PurchaseRequirementItem::getRequirementId, requirementId);
        //无明细的申请不允许提交
        if (purchaseRequirementItemMapper.selectCount(itemWrapper) == 0) {
            throw new RuntimeException("采购申请明细不能为空");
        }
        //构造更新条件
        LambdaUpdateWrapper<PurchaseRequirement> wrapper = new LambdaUpdateWrapper<>();
        //按主键定位申请单
        wrapper.eq(PurchaseRequirement::getRequirementId, requirementId);
        //附带草稿状态条件，避免并发下重复提交
        wrapper.eq(PurchaseRequirement::getStatus, "DRAFT");
        //状态置为待审批
        wrapper.set(PurchaseRequirement::getStatus, "PENDING");
        //审批状态重置为待审批（0）
        wrapper.set(PurchaseRequirement::getAuditStatus, 0);
        //清空历史审批人，支持驳回后重新提交
        wrapper.set(PurchaseRequirement::getAuditBy, null);
        //清空历史审批时间
        wrapper.set(PurchaseRequirement::getAuditTime, null);
        //清空历史审批意见
        wrapper.set(PurchaseRequirement::getAuditRemark, null);
        //执行更新，返回影响行数
        int rows = purchaseRequirementMapper.update(null, wrapper);
        //影响行数为0说明状态已被他人变更
        if (rows == 0) {
            throw new RuntimeException("采购申请状态已变更，请刷新后重试");
        }
        //返回影响行数
        return rows;
    }

    /**
     * 审批采购申请（仅管理员，单级审批：通过或驳回）
     * @param requirement 审批参数（requirementId、auditStatus、auditRemark）
     * @return 影响行数
     */
    @Override
    public int auditRequirement(PurchaseRequirement requirement) {
        //仅超级管理员可执行审批动作
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())) {
            throw new RuntimeException("仅超级管理员可审批采购申请");
        }
        //审批参数与申请ID必传
        if (requirement == null || requirement.getRequirementId() == null) {
            throw new RuntimeException("采购申请ID不能为空");
        }
        //审批结果只允许通过（1）或驳回（2）
        if (requirement.getAuditStatus() == null
                || (requirement.getAuditStatus() != 1 && requirement.getAuditStatus() != 2)) {
            throw new RuntimeException("审批结果不合法");
        }
        //查询数据库中的申请，用于状态校验
        PurchaseRequirement old = purchaseRequirementMapper.selectById(requirement.getRequirementId());
        //申请不存在时直接报错
        if (old == null) {
            throw new RuntimeException("采购申请不存在");
        }
        //仅待审批状态可执行审批
        if (!"PENDING".equals(old.getStatus())) {
            throw new RuntimeException("仅待审批状态的采购申请可审批");
        }
        //驳回时必须填写审批意见
        if (requirement.getAuditStatus() == 2 && !StringUtils.hasText(requirement.getAuditRemark())) {
            throw new RuntimeException("驳回时必须填写审批意见");
        }
        //构造更新对象
        PurchaseRequirement update = new PurchaseRequirement();
        //按主键定位申请单
        update.setRequirementId(requirement.getRequirementId());
        //通过置为已通过，驳回退回草稿（可修改后重新提交）
        update.setStatus(requirement.getAuditStatus() == 1 ? "APPROVED" : "DRAFT");
        //写入审批结果
        update.setAuditStatus(requirement.getAuditStatus());
        //审批人固定为当前登录用户
        update.setAuditBy(SecurityUtils.getUserId());
        //写入审批时间
        update.setAuditTime(new Date());
        //写入审批意见（通过时可为空）
        update.setAuditRemark(StringUtils.hasText(requirement.getAuditRemark()) ? requirement.getAuditRemark().trim() : null);
        //执行更新并返回影响行数
        return purchaseRequirementMapper.updateById(update);
    }
}
