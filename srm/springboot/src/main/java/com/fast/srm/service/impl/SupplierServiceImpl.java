package com.fast.srm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.Supplier;
import com.fast.srm.domain.SupplierFile;
import com.fast.srm.mapper.SupplierFileMapper;
import com.fast.srm.mapper.SupplierMapper;
import com.fast.srm.service.ISupplierService;
import com.fast.system.utils.SecurityUtils;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 供应商档案 service实现方法
 */
@Service
public class SupplierServiceImpl implements ISupplierService {
    @Resource
    private SupplierMapper supplierMapper;

    @Resource
    private SupplierFileMapper supplierFileMapper;

    //导出时的枚举中文映射（用 HashMap 兼容 null 查询）
    private static final Map<String, String> LEVEL_TEXT = new HashMap<>(Map.of(
            "STRATEGIC", "战略", "CORE", "核心", "GENERAL", "普通", "BACKUP", "备选"));
    private static final Map<String, String> STATUS_TEXT = new HashMap<>(Map.of(
            "QUALIFIED", "合格", "SUSPENDED", "暂停", "ELIMINATED", "淘汰", "BLACKLIST", "黑名单"));
    private static final Map<String, String> SOURCE_TEXT = new HashMap<>(Map.of(
            "DEVELOP", "自主开发", "REFER", "推荐", "OTHER", "其他"));

    /**
     * 分页查询供应商列表（非管理员只返回本人负责的数据）
     * @param page 分页对象
     * @param supplier 查询参数
     * @return 分页结果
     */
    @Override
    public Page<Supplier> selectSupplierList(Page<Supplier> page, Supplier supplier) {
        return supplierMapper.selectSupplierList(page, supplier);
    }

    /**
     * 按筛选条件查询导出数据（复用列表查询，超过 1 万行拒绝导出）
     * @param supplier 查询参数
     * @return 每行对应一个字符串列表，列顺序与导出表头一致
     */
    @Override
    public List<List<String>> selectSupplierExportData(Supplier supplier) {
        //构造分页对象：第 1 页、最多 10001 条，第三个参数 false 表示不执行 count 查询
        Page<Supplier> page = new Page<>(1, 10001, false);
        //复用列表分页查询（筛选条件与列表页一致），取出本页数据
        List<Supplier> list = supplierMapper.selectSupplierList(page, supplier).getRecords();
        //能查到 10001 条说明超过导出上限，提示缩小筛选范围
        if (list.size() > 10000) {
            throw new RuntimeException("导出数据超过 1 万行，请缩小筛选范围后重试");
        }
        //日期格式化器：创建时间统一输出 yyyy-MM-dd HH:mm:ss
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        //存放所有行数据，每行对应 Excel 的一行
        List<List<String>> rows = new ArrayList<>(list.size());
        //逐条供应商转换为一行单元格数据
        for (Supplier s : list) {
            //列顺序与导出表头 EXPORT_HEAD 严格一致
            List<String> row = new ArrayList<>(15);
            //供应商编码
            row.add(s.getSupplierCode());
            //供应商名称
            row.add(s.getSupplierName());
            //等级：英文枚举转中文
            row.add(LEVEL_TEXT.getOrDefault(s.getSupplierLevel(), s.getSupplierLevel()));
            //状态：英文枚举转中文
            row.add(STATUS_TEXT.getOrDefault(s.getSupplierStatus(), s.getSupplierStatus()));
            //主联系人
            row.add(s.getContactName());
            //联系电话
            row.add(s.getContactPhone());
            //详细地址
            row.add(s.getAddress());
            //开户行
            row.add(s.getBankName());
            //银行账号（导出完整账号）
            row.add(s.getBankAccount());
            //账户名称
            row.add(s.getAccountName());
            //负责采购员
            row.add(s.getBuyerName());
            //来源：英文枚举转中文
            row.add(SOURCE_TEXT.getOrDefault(s.getSourceType(), s.getSourceType()));
            //标签
            row.add(s.getTags());
            //创建时间：格式化为 yyyy-MM-dd HH:mm:ss
            row.add(sdf.format(s.getCreateTime()));
            //备注
            row.add(s.getRemark());
            //把这一行加入结果集
            rows.add(row);
        }
        //返回全部行数据，供 Controller 写入 Excel
        return rows;
    }

    /**
     * 根据ID查询供应商详情
     * @param supplierId 供应商ID
     * @return 供应商信息
     */
    @Override
    public Supplier selectSupplierById(Long supplierId) {
        Supplier supplier = supplierMapper.selectSupplierById(supplierId);
        if (supplier == null) {
            throw new RuntimeException("供应商不存在");
        }
        return supplier;
    }

    /**
     * 新增供应商（系统生成编码，状态与等级取默认值）
     * @param supplier 供应商信息
     * @return 影响行数
     */
    @Override
    public int insertSupplier(Supplier supplier) {
        if (!StringUtils.hasText(supplier.getSupplierName())) {
            throw new RuntimeException("供应商名称不能为空");
        }
        if (supplier.getBuyerId() == null) {
            supplier.setBuyerId(SecurityUtils.getUserId());
        }
        //供应商编码：SUP + UUID前8位
        supplier.setSupplierCode("SUP" + UUID.randomUUID().toString().replace("-", "").substring(0, 8));
        return supplierMapper.insert(supplier);
    }

    /**
     * 修改供应商（编码、状态、等级不允许修改）
     * @param supplier 供应商信息
     * @return 影响行数
     */
    @Override
    public int updateSupplier(Supplier supplier) {
        if (supplier.getSupplierId() == null) {
            throw new RuntimeException("供应商ID不能为空");
        }
        if (!StringUtils.hasText(supplier.getSupplierName())) {
            throw new RuntimeException("供应商名称不能为空");
        }
        return supplierMapper.updateById(supplier);
    }

    /**
     * 删除供应商（物理删除，同时删除其附件记录，磁盘文件保留）
     * @param supplierIds 供应商ID数组
     * @return 影响行数
     */
    @Override
    @Transactional
    public int deleteSupplierByIds(Long[] supplierIds) {
        LambdaQueryWrapper<SupplierFile> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(SupplierFile::getSupplierId, Arrays.asList(supplierIds));
        supplierFileMapper.delete(wrapper);
        return supplierMapper.deleteBatchIds(Arrays.asList(supplierIds));
    }
}
