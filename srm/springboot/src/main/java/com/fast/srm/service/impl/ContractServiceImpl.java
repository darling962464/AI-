package com.fast.srm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.Contract;
import com.fast.srm.domain.Inquiry;
import com.fast.srm.domain.Supplier;
import com.fast.srm.mapper.ContractMapper;
import com.fast.srm.mapper.InquiryMapper;
import com.fast.srm.mapper.SupplierMapper;
import com.fast.srm.service.IContractService;
import com.fast.system.constants.RoleIdConstants;
import com.fast.system.utils.SecurityUtils;
import jakarta.annotation.Resource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * 采购合同 service实现方法
 */
@Service
public class ContractServiceImpl implements IContractService {
    @Resource
    private ContractMapper contractMapper;

    @Resource
    private SupplierMapper supplierMapper;

    @Resource
    private InquiryMapper inquiryMapper;

    /**
     * 分页查询合同列表（非管理员只返回本人负责的数据）
     * @param page 分页对象
     * @param query 查询参数
     * @return 分页结果
     */
    @Override
    public Page<Contract> selectContractList(Page<Contract> page, Contract query) {
        //数据权限：非管理员只查询本人负责的合同
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())) {
            //把当前用户ID写入查询条件，由 SQL 按 buyer_id 过滤
            query.setBuyerScopeId(SecurityUtils.getUserId());
        }
        //执行分页查询并返回结果
        return contractMapper.selectContractList(page, query);
    }

    /**
     * 根据ID查询合同详情
     * @param contractId 合同ID
     * @return 采购合同
     */
    @Override
    public Contract selectContractById(Long contractId) {
        //按主键查询（联表带出采购员与审批人姓名）
        Contract contract = contractMapper.selectContractById(contractId);
        //记录不存在时直接报错，避免后续空指针
        if (contract == null) {
            throw new RuntimeException("合同不存在");
        }
        //数据权限：非管理员只能查看本人负责的合同
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与合同归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(contract.getBuyerId())) {
            throw new RuntimeException("无权查看他人的合同");
        }
        //返回合同详情
        return contract;
    }

    /**
     * 新增合同（系统生成单号，供应商快照与归属由后端补全）
     * @param contract 采购合同
     * @return 影响行数
     */
    @Override
    @Transactional
    public int insertContract(Contract contract) {
        //校验合同名称必填
        if (!StringUtils.hasText(contract.getContractName())) {
            throw new RuntimeException("合同名称不能为空");
        }
        //校验供应商必选
        if (contract.getSupplierId() == null) {
            throw new RuntimeException("请选择供应商");
        }
        //按供应商ID查询档案，用于状态校验与快照
        Supplier supplier = supplierMapper.selectById(contract.getSupplierId());
        //供应商不存在时提示重新选择
        if (supplier == null) {
            throw new RuntimeException("供应商不存在，请重新选择");
        }
        //只有合格供应商才能签订合同
        if (!"QUALIFIED".equals(supplier.getSupplierStatus())) {
            throw new RuntimeException("当前供应商不是合格状态，不能签订合同");
        }
        //合同金额必填且不能为负数
        if (contract.getAmount() == null || contract.getAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new RuntimeException("合同金额不能为空且不能为负数");
        }
        //生效日期必填
        if (contract.getEffectiveDate() == null) {
            throw new RuntimeException("生效日期不能为空");
        }
        //到期日期必填
        if (contract.getExpireDate() == null) {
            throw new RuntimeException("到期日期不能为空");
        }
        //到期日期不能早于生效日期
        if (contract.getExpireDate().before(contract.getEffectiveDate())) {
            throw new RuntimeException("到期日期不能早于生效日期");
        }
        //新建合同主键由数据库自增，忽略前端传入的主键
        contract.setContractId(null);
        //写入供应商编码与名称快照，避免供应商改名影响历史合同
        contract.setSupplierCode(supplier.getSupplierCode());
        contract.setSupplierName(supplier.getSupplierName());
        //采购员默认为当前登录用户，同时作为数据权限归属
        contract.setBuyerId(SecurityUtils.getUserId());
        //新建合同固定为草稿状态
        contract.setStatus("DRAFT");
        //审批状态初始为待审批（0）
        contract.setAuditStatus(0);
        //新建阶段不接受签署、审批、终止与来源单据字段，统一置空
        contract.setSignDate(null);
        contract.setAuditBy(null);
        contract.setAuditTime(null);
        contract.setAuditRemark(null);
        contract.setTerminateReason(null);
        contract.setSourceInquiryId(null);
        contract.setSourceInquiryNo(null);
        //单号前缀：CT+当天日期（yyyyMMdd）
        String prefix = "CT" + new SimpleDateFormat("yyyyMMdd").format(new Date());
        //影响行数，插入成功后赋值
        int rows = 0;
        //单号冲突时最多重试3次
        for (int i = 0; i < 3; i++) {
            //查询当天已存在的最大单号
            String maxNo = contractMapper.selectMaxContractNo(prefix);
            //无当天单号从1开始，否则在最大流水上+1
            int seq = maxNo == null ? 1 : Integer.parseInt(maxNo.substring(prefix.length())) + 1;
            //拼接4位当日流水，如 CT202611300001
            contract.setContractNo(prefix + String.format("%04d", seq));
            try {
                //插入主表，主键自动回填到 contractId
                rows = contractMapper.insert(contract);
                //插入成功立即结束重试循环
                break;
            } catch (DuplicateKeyException e) {
                //单号被并发请求占用，重新取号重试
                if (i == 2) {
                    //3次均冲突则提示用户重试
                    throw new RuntimeException("合同单号生成失败，请重试");
                }
            }
        }
        //返回主表影响行数
        return rows;
    }

    /**
     * 修改合同（仅草稿可改，系统字段不接受前端覆盖）
     * @param contract 采购合同
     * @return 影响行数
     */
    @Override
    @Transactional
    public int updateContract(Contract contract) {
        //合同ID必传
        if (contract.getContractId() == null) {
            throw new RuntimeException("合同ID不能为空");
        }
        //查询数据库中的原合同，用于状态与归属校验
        Contract old = contractMapper.selectById(contract.getContractId());
        //原合同不存在时直接报错
        if (old == null) {
            throw new RuntimeException("合同不存在");
        }
        //仅草稿状态可编辑
        if (!"DRAFT".equals(old.getStatus())) {
            throw new RuntimeException("仅草稿状态的合同可编辑");
        }
        //数据权限：非管理员只能修改本人负责的合同
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与合同归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(old.getBuyerId())) {
            throw new RuntimeException("无权修改他人的合同");
        }
        //校验合同名称必填
        if (!StringUtils.hasText(contract.getContractName())) {
            throw new RuntimeException("合同名称不能为空");
        }
        //校验供应商必选
        if (contract.getSupplierId() == null) {
            throw new RuntimeException("请选择供应商");
        }
        //按供应商ID查询档案，用于状态校验与快照
        Supplier supplier = supplierMapper.selectById(contract.getSupplierId());
        //供应商不存在时提示重新选择
        if (supplier == null) {
            throw new RuntimeException("供应商不存在，请重新选择");
        }
        //只有合格供应商才能签订合同
        if (!"QUALIFIED".equals(supplier.getSupplierStatus())) {
            throw new RuntimeException("当前供应商不是合格状态，不能签订合同");
        }
        //合同金额必填且不能为负数
        if (contract.getAmount() == null || contract.getAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new RuntimeException("合同金额不能为空且不能为负数");
        }
        //生效日期必填
        if (contract.getEffectiveDate() == null) {
            throw new RuntimeException("生效日期不能为空");
        }
        //到期日期必填
        if (contract.getExpireDate() == null) {
            throw new RuntimeException("到期日期不能为空");
        }
        //到期日期不能早于生效日期
        if (contract.getExpireDate().before(contract.getEffectiveDate())) {
            throw new RuntimeException("到期日期不能早于生效日期");
        }
        //供应商快照随所选供应商重算
        contract.setSupplierCode(supplier.getSupplierCode());
        contract.setSupplierName(supplier.getSupplierName());
        //单号、归属、状态与来源单据以数据库记录为准，不接受前端覆盖
        contract.setContractNo(old.getContractNo());
        contract.setBuyerId(old.getBuyerId());
        contract.setSourceInquiryId(old.getSourceInquiryId());
        contract.setSourceInquiryNo(old.getSourceInquiryNo());
        contract.setStatus(old.getStatus());
        contract.setAuditStatus(old.getAuditStatus());
        contract.setAuditBy(old.getAuditBy());
        contract.setAuditTime(old.getAuditTime());
        contract.setAuditRemark(old.getAuditRemark());
        contract.setSignDate(old.getSignDate());
        contract.setTerminateReason(old.getTerminateReason());
        //创建时间不允许修改
        contract.setCreateTime(null);
        //按主键更新草稿合同
        return contractMapper.updateById(contract);
    }

    /**
     * 删除合同（仅草稿，物理删除）
     * @param contractIds 合同ID数组
     * @return 影响行数
     */
    @Override
    @Transactional
    public int deleteContractByIds(Long[] contractIds) {
        //合同ID数组不能为空
        if (contractIds == null || contractIds.length == 0) {
            throw new RuntimeException("请选择要删除的合同");
        }
        //逐个校验后再删除，避免部分失败留下脏数据
        for (Long contractId : contractIds) {
            //按主键查询合同
            Contract contract = contractMapper.selectById(contractId);
            //合同不存在时提示
            if (contract == null) {
                throw new RuntimeException("合同不存在");
            }
            //仅草稿状态可删除
            if (!"DRAFT".equals(contract.getStatus())) {
                throw new RuntimeException("仅草稿状态的合同可删除");
            }
            //数据权限：非管理员只能删除本人负责的合同
            if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                    //当前登录用户与合同归属采购员不一致时拒绝
                    && !SecurityUtils.getUserId().equals(contract.getBuyerId())) {
                throw new RuntimeException("无权删除他人的合同");
            }
        }
        //逐个物理删除
        int rows = 0;
        for (Long contractId : contractIds) {
            rows += contractMapper.deleteById(contractId);
        }
        //返回删除行数
        return rows;
    }

    /**
     * 由定标结果生成合同草稿（带出中标供应商与中标金额，同一询价单仅生成一次）
     * @param contract 采购合同（含来源询价单ID）
     * @return 生成的采购合同
     */
    @Override
    @Transactional
    public Contract convertContract(Contract contract) {
        //来源询价单ID必传
        if (contract.getInquiryId() == null) {
            throw new RuntimeException("询价单ID不能为空");
        }
        //查询询价单，用于状态与中标结果校验
        Inquiry inquiry = inquiryMapper.selectById(contract.getInquiryId());
        //询价单不存在时直接报错
        if (inquiry == null) {
            throw new RuntimeException("询价单不存在");
        }
        //仅已定标状态可生成合同
        if (!"AWARDED".equals(inquiry.getStatus())) {
            throw new RuntimeException("仅已定标的询价可生成合同");
        }
        //同一询价单只允许生成一份合同，防止重复下单
        Long exists = contractMapper.selectCount(new LambdaQueryWrapper<Contract>()
                //限定当前来源询价单
                .eq(Contract::getSourceInquiryId, inquiry.getInquiryId()));
        //已存在合同时拦截
        if (exists != null && exists > 0) {
            throw new RuntimeException("该询价单已生成过合同");
        }
        //校验合同名称必填
        if (!StringUtils.hasText(contract.getContractName())) {
            throw new RuntimeException("合同名称不能为空");
        }
        //按中标供应商ID查询档案，用于状态校验
        Supplier supplier = supplierMapper.selectById(inquiry.getAwardSupplierId());
        //中标供应商不存在时提示
        if (supplier == null) {
            throw new RuntimeException("中标供应商不存在");
        }
        //只有合格供应商才能签订合同
        if (!"QUALIFIED".equals(supplier.getSupplierStatus())) {
            throw new RuntimeException("当前供应商不是合格状态，不能签订合同");
        }
        //合同金额必填且不能为负数
        if (contract.getAmount() == null || contract.getAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new RuntimeException("合同金额不能为空且不能为负数");
        }
        //生效日期必填
        if (contract.getEffectiveDate() == null) {
            throw new RuntimeException("生效日期不能为空");
        }
        //到期日期必填
        if (contract.getExpireDate() == null) {
            throw new RuntimeException("到期日期不能为空");
        }
        //到期日期不能早于生效日期
        if (contract.getExpireDate().before(contract.getEffectiveDate())) {
            throw new RuntimeException("到期日期不能早于生效日期");
        }
        //生成合同主键由数据库自增，忽略前端传入的主键
        contract.setContractId(null);
        //写入供应商快照：优先取定标时的快照，缺失时回退到供应商档案
        contract.setSupplierId(supplier.getSupplierId());
        contract.setSupplierCode(StringUtils.hasText(inquiry.getAwardSupplierCode())
                ? inquiry.getAwardSupplierCode() : supplier.getSupplierCode());
        contract.setSupplierName(StringUtils.hasText(inquiry.getAwardSupplierName())
                ? inquiry.getAwardSupplierName() : supplier.getSupplierName());
        //合同归属询价单采购员，保持数据权限一致
        contract.setBuyerId(inquiry.getBuyerId());
        //记录来源询价单，作为防重复生成的依据
        contract.setSourceInquiryId(inquiry.getInquiryId());
        contract.setSourceInquiryNo(inquiry.getInquiryNo());
        //生成合同固定为草稿状态
        contract.setStatus("DRAFT");
        //审批状态初始为待审批（0）
        contract.setAuditStatus(0);
        //生成阶段不接受签署、审批与终止字段，统一置空
        contract.setSignDate(null);
        contract.setAuditBy(null);
        contract.setAuditTime(null);
        contract.setAuditRemark(null);
        contract.setTerminateReason(null);
        //单号前缀：CT+当天日期（yyyyMMdd）
        String prefix = "CT" + new SimpleDateFormat("yyyyMMdd").format(new Date());
        //单号冲突时最多重试3次
        for (int i = 0; i < 3; i++) {
            //查询当天已存在的最大单号
            String maxNo = contractMapper.selectMaxContractNo(prefix);
            //无当天单号从1开始，否则在最大流水上+1
            int seq = maxNo == null ? 1 : Integer.parseInt(maxNo.substring(prefix.length())) + 1;
            //拼接4位当日流水，如 CT202611300001
            contract.setContractNo(prefix + String.format("%04d", seq));
            try {
                //插入合同并回填主键
                contractMapper.insert(contract);
                //插入成功立即结束重试循环
                break;
            } catch (DuplicateKeyException e) {
                //单号被并发请求占用，重新取号重试
                if (i == 2) {
                    //3次均冲突则提示用户重试
                    throw new RuntimeException("合同单号生成失败，请重试");
                }
            }
        }
        //返回生成的合同，便于前端提示与跳转
        return contract;
    }

    /**
     * 提交合同审批（仅草稿，提交后状态置审批中）
     * @param contractId 合同ID
     * @return 影响行数
     */
    @Override
    @Transactional
    public int submitContract(Long contractId) {
        //合同ID必传
        if (contractId == null) {
            throw new RuntimeException("合同ID不能为空");
        }
        //查询数据库中的合同，用于状态与归属校验
        Contract contract = contractMapper.selectById(contractId);
        //合同不存在时直接报错
        if (contract == null) {
            throw new RuntimeException("合同不存在");
        }
        //仅草稿状态可提交审批
        if (!"DRAFT".equals(contract.getStatus())) {
            throw new RuntimeException("仅草稿状态的合同可提交审批");
        }
        //数据权限：非管理员只能提交本人负责的合同
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与合同归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(contract.getBuyerId())) {
            throw new RuntimeException("无权提交他人的合同");
        }
        //按供应商ID查询档案，用于签约资格复核
        Supplier supplier = supplierMapper.selectById(contract.getSupplierId());
        //供应商不存在时提示
        if (supplier == null) {
            throw new RuntimeException("供应商不存在，请重新选择");
        }
        //只有合格供应商才能签订合同
        if (!"QUALIFIED".equals(supplier.getSupplierStatus())) {
            throw new RuntimeException("当前供应商不是合格状态，不能提交审批");
        }
        //构造更新条件
        LambdaUpdateWrapper<Contract> wrapper = new LambdaUpdateWrapper<>();
        //按主键定位合同
        wrapper.eq(Contract::getContractId, contractId);
        //附带草稿状态条件，避免并发下重复提交
        wrapper.eq(Contract::getStatus, "DRAFT");
        //状态置为审批中
        wrapper.set(Contract::getStatus, "PENDING");
        //审批状态重置为待审批（0）
        wrapper.set(Contract::getAuditStatus, 0);
        //清空历史审批人，支持驳回后重新提交
        wrapper.set(Contract::getAuditBy, null);
        //清空历史审批时间
        wrapper.set(Contract::getAuditTime, null);
        //清空历史审批意见
        wrapper.set(Contract::getAuditRemark, null);
        //执行更新，返回影响行数
        int rows = contractMapper.update(null, wrapper);
        //影响行数为0说明状态已被他人变更
        if (rows == 0) {
            throw new RuntimeException("合同状态已变更，请刷新后重试");
        }
        //返回影响行数
        return rows;
    }

    /**
     * 审批合同（通过置待签署，驳回退回草稿）
     * @param contract 采购合同（含合同ID、审批结果、审批意见）
     * @return 影响行数
     */
    @Override
    @Transactional
    public int auditContract(Contract contract) {
        //仅超级管理员可执行审批动作
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())) {
            throw new RuntimeException("仅超级管理员可审批合同");
        }
        //审批参数与合同ID必传
        if (contract == null || contract.getContractId() == null) {
            throw new RuntimeException("合同ID不能为空");
        }
        //审批结果只允许通过（1）或驳回（2）
        if (contract.getAuditStatus() == null
                || (contract.getAuditStatus() != 1 && contract.getAuditStatus() != 2)) {
            throw new RuntimeException("审批结果不合法");
        }
        //查询数据库中的合同，用于状态校验
        Contract old = contractMapper.selectById(contract.getContractId());
        //合同不存在时直接报错
        if (old == null) {
            throw new RuntimeException("合同不存在");
        }
        //仅审批中状态可执行审批
        if (!"PENDING".equals(old.getStatus())) {
            throw new RuntimeException("仅审批中状态的合同可审批");
        }
        //驳回时必须填写审批意见
        if (contract.getAuditStatus() == 2 && !StringUtils.hasText(contract.getAuditRemark())) {
            throw new RuntimeException("驳回时必须填写审批意见");
        }
        //构造更新对象
        Contract update = new Contract();
        //按主键定位合同
        update.setContractId(contract.getContractId());
        //通过置为待签署，驳回退回草稿（可修改后重新提交）
        update.setStatus(contract.getAuditStatus() == 1 ? "SIGNING" : "DRAFT");
        //写入审批结果
        update.setAuditStatus(contract.getAuditStatus());
        //审批人固定为当前登录用户
        update.setAuditBy(SecurityUtils.getUserId());
        //写入审批时间
        update.setAuditTime(new Date());
        //写入审批意见（通过时可为空）
        update.setAuditRemark(StringUtils.hasText(contract.getAuditRemark()) ? contract.getAuditRemark().trim() : null);
        //执行更新并返回影响行数
        return contractMapper.updateById(update);
    }

    /**
     * 登记合同签署（仅待签署，登记签署与生效日期后置为已生效）
     * @param contract 采购合同（含合同ID、签署日期、生效日期）
     * @return 影响行数
     */
    @Override
    @Transactional
    public int registerSign(Contract contract) {
        //合同ID必传
        if (contract == null || contract.getContractId() == null) {
            throw new RuntimeException("合同ID不能为空");
        }
        //查询数据库中的合同，用于状态与归属校验
        Contract old = contractMapper.selectById(contract.getContractId());
        //合同不存在时直接报错
        if (old == null) {
            throw new RuntimeException("合同不存在");
        }
        //仅待签署状态可登记签署
        if (!"SIGNING".equals(old.getStatus())) {
            throw new RuntimeException("仅待签署状态的合同可登记签署");
        }
        //数据权限：非管理员只能登记本人负责的合同
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与合同归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(old.getBuyerId())) {
            throw new RuntimeException("无权登记他人的合同");
        }
        //签署日期必填
        if (contract.getSignDate() == null) {
            throw new RuntimeException("签署日期不能为空");
        }
        //生效日期必填
        if (contract.getEffectiveDate() == null) {
            throw new RuntimeException("生效日期不能为空");
        }
        //生效日期不得晚于到期日期
        if (contract.getEffectiveDate().after(old.getExpireDate())) {
            throw new RuntimeException("生效日期不得晚于到期日期");
        }
        //构造更新条件
        LambdaUpdateWrapper<Contract> wrapper = new LambdaUpdateWrapper<>();
        //按主键定位合同
        wrapper.eq(Contract::getContractId, contract.getContractId());
        //附带待签署状态条件，避免并发下重复登记
        wrapper.eq(Contract::getStatus, "SIGNING");
        //写入签署日期
        wrapper.set(Contract::getSignDate, contract.getSignDate());
        //写入登记时确认的生效日期
        wrapper.set(Contract::getEffectiveDate, contract.getEffectiveDate());
        //状态置为已生效
        wrapper.set(Contract::getStatus, "EFFECTIVE");
        //执行更新，返回影响行数
        int rows = contractMapper.update(null, wrapper);
        //影响行数为0说明状态已被他人变更
        if (rows == 0) {
            throw new RuntimeException("合同状态已变更，请刷新后重试");
        }
        //返回影响行数
        return rows;
    }

    /**
     * 终止合同（仅已生效状态，终止原因必填）
     * @param contract 采购合同（含合同ID、终止原因）
     * @return 影响行数
     */
    @Override
    @Transactional
    public int terminateContract(Contract contract) {
        //合同ID必传
        if (contract == null || contract.getContractId() == null) {
            throw new RuntimeException("合同ID不能为空");
        }
        //查询数据库中的合同，用于状态与归属校验
        Contract old = contractMapper.selectById(contract.getContractId());
        //合同不存在时直接报错
        if (old == null) {
            throw new RuntimeException("合同不存在");
        }
        //仅已生效状态可终止
        if (!"EFFECTIVE".equals(old.getStatus())) {
            throw new RuntimeException("仅已生效状态的合同可终止");
        }
        //数据权限：非管理员只能终止本人负责的合同
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与合同归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(old.getBuyerId())) {
            throw new RuntimeException("无权终止他人的合同");
        }
        //终止原因必填
        if (!StringUtils.hasText(contract.getTerminateReason())) {
            throw new RuntimeException("终止原因不能为空");
        }
        //构造更新条件
        LambdaUpdateWrapper<Contract> wrapper = new LambdaUpdateWrapper<>();
        //按主键定位合同
        wrapper.eq(Contract::getContractId, contract.getContractId());
        //附带已生效状态条件，避免并发下重复终止
        wrapper.eq(Contract::getStatus, "EFFECTIVE");
        //状态置为已终止
        wrapper.set(Contract::getStatus, "TERMINATED");
        //写入终止原因（去首尾空格）
        wrapper.set(Contract::getTerminateReason, contract.getTerminateReason().trim());
        //执行更新，返回影响行数
        int rows = contractMapper.update(null, wrapper);
        //影响行数为0说明状态已被他人变更
        if (rows == 0) {
            throw new RuntimeException("合同状态已变更，请刷新后重试");
        }
        //返回影响行数
        return rows;
    }

    /**
     * 作废合同（仅草稿状态，作废原因必填，原因存入 terminate_reason）
     * @param contract 采购合同（含合同ID、作废原因）
     * @return 影响行数
     */
    @Override
    @Transactional
    public int cancelContract(Contract contract) {
        //合同ID必传
        if (contract == null || contract.getContractId() == null) {
            throw new RuntimeException("合同ID不能为空");
        }
        //查询数据库中的合同，用于状态与归属校验
        Contract old = contractMapper.selectById(contract.getContractId());
        //合同不存在时直接报错
        if (old == null) {
            throw new RuntimeException("合同不存在");
        }
        //仅草稿状态可作废
        if (!"DRAFT".equals(old.getStatus())) {
            throw new RuntimeException("仅草稿状态的合同可作废");
        }
        //数据权限：非管理员只能作废本人负责的合同
        if (!RoleIdConstants.ADMIN_ROLE_ID.equals(SecurityUtils.getLoginUser().getUser().getRoleId())
                //当前登录用户与合同归属采购员不一致时拒绝
                && !SecurityUtils.getUserId().equals(old.getBuyerId())) {
            throw new RuntimeException("无权作废他人的合同");
        }
        //作废原因必填
        if (!StringUtils.hasText(contract.getTerminateReason())) {
            throw new RuntimeException("作废原因不能为空");
        }
        //构造更新条件
        LambdaUpdateWrapper<Contract> wrapper = new LambdaUpdateWrapper<>();
        //按主键定位合同
        wrapper.eq(Contract::getContractId, contract.getContractId());
        //附带草稿状态条件，避免并发下重复作废
        wrapper.eq(Contract::getStatus, "DRAFT");
        //状态置为已作废
        wrapper.set(Contract::getStatus, "CANCELLED");
        //写入作废原因（复用终止原因字段，去首尾空格）
        wrapper.set(Contract::getTerminateReason, contract.getTerminateReason().trim());
        //执行更新，返回影响行数
        int rows = contractMapper.update(null, wrapper);
        //影响行数为0说明状态已被他人变更
        if (rows == 0) {
            throw new RuntimeException("合同状态已变更，请刷新后重试");
        }
        //返回影响行数
        return rows;
    }
}
