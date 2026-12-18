package com.fast.srm.service.impl;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.Material;
import com.fast.srm.domain.MaterialCategory;
import com.fast.srm.domain.MaterialImportResult;
import com.fast.srm.domain.MaterialImportRow;
import com.fast.srm.mapper.MaterialCategoryMapper;
import com.fast.srm.mapper.MaterialMapper;
import com.fast.srm.service.IMaterialService;
import jakarta.annotation.Resource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.InputStream;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 物料档案 service实现方法
 */
@Service
public class MaterialServiceImpl implements IMaterialService {
    @Resource
    private MaterialMapper materialMapper;

    @Resource
    private MaterialCategoryMapper materialCategoryMapper;

    /**
     * 分页查询物料列表（支持分类及其下级分类筛选）
     * @param page 分页对象
     * @param material 查询参数
     * @return 分页结果
     */
    @Override
    public Page<Material> selectMaterialList(Page<Material> page, Material material) {
        //编码筛选参数：有值则去掉首尾空格，无值传 null
        String materialCode = StringUtils.hasText(material.getMaterialCode()) ? material.getMaterialCode().trim() : null;
        //名称筛选参数：有值则去掉首尾空格，无值传 null
        String materialName = StringUtils.hasText(material.getMaterialName()) ? material.getMaterialName().trim() : null;
        //创建查询条件构造器
        LambdaQueryWrapper<Material> wrapper = new LambdaQueryWrapper<Material>()
                //编码模糊匹配（materialCode 为 null 时条件不生效）
                .like(materialCode != null, Material::getMaterialCode, materialCode)
                //名称模糊匹配（materialName 为 null 时条件不生效）
                .like(materialName != null, Material::getMaterialName, materialName)
                //是否关键件精确匹配（未传时不生效）
                .eq(material.getIsKeyMaterial() != null, Material::getIsKeyMaterial, material.getIsKeyMaterial())
                //按主键倒序，新建物料排在前面
                .orderByDesc(Material::getMaterialId);

        //分类数据缓存：分类筛选时先查出来，后面填充分类路径时可直接复用
        List<MaterialCategory> allCategories = null;
        //只有传了分类ID才拼接分类条件
        if (material.getCategoryId() != null) {
            //查询全部分类（分类表数据量小，一次查全）
            allCategories = materialCategoryMapper.selectList(null);
            //存放“当前分类 + 全部下级分类”的ID集合
            List<Long> categoryIds = new ArrayList<>();
            //先把当前分类ID放入集合
            categoryIds.add(material.getCategoryId());
            //边遍历边追加：每处理一个父ID，就把它的子分类追加到集合尾部，实现逐层向下展开
            for (int i = 0; i < categoryIds.size(); i++) {
                //当前处理的父分类ID
                Long parentId = categoryIds.get(i);
                //遍历全部分类，寻找父ID等于当前节点的子分类
                for (MaterialCategory category : allCategories) {
                    //父ID匹配且尚未加入集合（防止重复加入或脏数据成环）
                    if (parentId.equals(category.getParentId()) && !categoryIds.contains(category.getMaterialCategoryId())) {
                        //把子分类ID追加到集合
                        categoryIds.add(category.getMaterialCategoryId());
                    }
                }
            }
            //把“当前分类及全部下级分类”作为 IN 条件
            wrapper.in(Material::getCategoryId, categoryIds);
        }

        //执行分页查询
        Page<Material> result = materialMapper.selectPage(page, wrapper);

        //本页有数据才需要填充分类信息
        if (!result.getRecords().isEmpty()) {
            //前面分类筛选时已查过则直接复用，避免重复查询数据库
            if (allCategories == null) {
                //未查过则查询全部分类
                allCategories = materialCategoryMapper.selectList(null);
            }
            //创建 id -> 分类 的映射表，方便按ID快速取分类
            Map<Long, MaterialCategory> categoryMap = new HashMap<>(allCategories.size());
            //遍历全部分类，写入映射表
            for (MaterialCategory category : allCategories) {
                //key=分类ID，value=分类对象
                categoryMap.put(category.getMaterialCategoryId(), category);
            }
            //逐条物料填充分类名称与全路径
            for (Material item : result.getRecords()) {
                //按物料的分类ID取出分类
                MaterialCategory category = categoryMap.get(item.getCategoryId());
                //分类已被删除时跳过，前端显示占位符
                if (category == null) {
                    continue;
                }
                //存放从根分类到当前分类的名称（按根 -> 子顺序）
                List<String> names = new ArrayList<>();
                //从当前分类开始向上回溯
                MaterialCategory cursor = category;
                //循环保险：最多回溯 10 层，防止脏数据成环导致死循环
                int guard = 0;
                //cursor 为空或达到层级上限时结束
                while (cursor != null && guard++ < 10) {
                    //把当前分类名称插入到列表头部，保证最终顺序是根 -> 子
                    names.add(0, cursor.getCategoryName());
                    //取出当前分类的上级ID
                    Long parentId = cursor.getParentId();
                    //上级为 0 或空表示已到根分类，结束回溯
                    if (parentId == null || parentId == 0) {
                        break;
                    }
                    //继续向上查找上级分类
                    cursor = categoryMap.get(parentId);
                }
                //设置分类名称（叶子分类名）
                item.setCategoryName(category.getCategoryName());
                //设置分类全路径，如：金属件 / 五金标准件 / 螺丝
                item.setCategoryPath(String.join(" / ", names));
            }
        }
        //返回分页结果
        return result;
    }

    /**
     * 按筛选条件查询导出数据（复用列表查询，超过 1 万行拒绝导出）
     * @param material 查询参数
     * @return 每行对应一个字符串列表，列顺序与导出表头一致
     */
    @Override
    public List<List<String>> selectMaterialExportData(Material material) {
        //构造分页对象：第 1 页、最多 10001 条，第三个参数 false 表示不执行 count 查询
        Page<Material> page = new Page<>(1, 10001, false);
        //复用列表查询（筛选条件与列表页一致，含分类下级展开与分类路径填充）
        List<Material> list = selectMaterialList(page, material).getRecords();
        //能查到 10001 条说明超过导出上限，提示缩小筛选范围
        if (list.size() > 10000) {
            throw new RuntimeException("导出数据超过 1 万行，请缩小筛选范围后重试");
        }
        //日期格式化器：创建时间统一输出 yyyy-MM-dd HH:mm:ss
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        //存放所有行数据，每行对应 Excel 的一行
        List<List<String>> rows = new ArrayList<>(list.size());
        //逐条物料转换为一行单元格数据
        for (Material m : list) {
            //列顺序与导出表头 EXPORT_HEAD 严格一致
            List<String> row = new ArrayList<>(10);
            //物料编码
            row.add(m.getMaterialCode());
            //物料名称
            row.add(m.getMaterialName());
            //规格型号
            row.add(m.getSpec());
            //单位
            row.add(m.getUnit());
            //所属分类：全路径，如 金属件 / 五金标准件 / 螺丝
            row.add(m.getCategoryPath());
            //关键件：1 是 / 0 否
            row.add(m.getIsKeyMaterial() != null && m.getIsKeyMaterial() == 1 ? "是" : "否");
            //默认税率：如 13%，为空时输出空字符串
            row.add(m.getDefaultTaxRate() == null
                    ? "" : m.getDefaultTaxRate().stripTrailingZeros().toPlainString() + "%");
            //检验要求
            row.add(m.getInspectRequirement());
            //创建时间：为空时输出空字符串，避免格式化空值报错
            row.add(m.getCreateTime() == null ? "" : sdf.format(m.getCreateTime()));
            //备注
            row.add(m.getRemark());
            //把这一行加入结果集
            rows.add(row);
        }
        //返回全部行数据，供 Controller 写入 Excel
        return rows;
    }

    /**
     * 查询启用状态的末级分类全路径（供导入模板“可用分类”页使用）
     * @return 分类全路径列表，如 金属件/五金标准件/螺丝
     */
    @Override
    public List<String> selectMaterialImportCategoryPaths() {
        //查询全部分类（分类表数据量小，一次查全）
        List<MaterialCategory> allCategories = materialCategoryMapper.selectList(null);
        //id -> 分类 映射，用于向上回溯拼接路径
        Map<Long, MaterialCategory> categoryMap = new HashMap<>(allCategories.size());
        for (MaterialCategory category : allCategories) {
            categoryMap.put(category.getMaterialCategoryId(), category);
        }
        //存放可用分类全路径
        List<String> paths = new ArrayList<>();
        //逐个筛选：启用且没有下级的末级分类
        for (MaterialCategory category : allCategories) {
            //停用分类不可用
            if (!"ENABLE".equals(category.getStatus())) {
                continue;
            }
            //存在下级说明不是末级分类
            boolean hasChild = false;
            for (MaterialCategory item : allCategories) {
                if (category.getMaterialCategoryId().equals(item.getParentId())) {
                    hasChild = true;
                    break;
                }
            }
            if (hasChild) {
                continue;
            }
            //从当前分类向上回溯拼接全路径（按根 -> 子顺序）
            List<String> names = new ArrayList<>();
            MaterialCategory cursor = category;
            //循环保险：最多回溯 10 层，防止脏数据成环
            int guard = 0;
            while (cursor != null && guard++ < 10) {
                names.add(0, cursor.getCategoryName().trim());
                Long parentId = cursor.getParentId();
                if (parentId == null || parentId == 0) {
                    break;
                }
                cursor = categoryMap.get(parentId);
            }
            //统一用半角 / 连接
            paths.add(String.join("/", names));
        }
        //按字典序排序，方便在模板中查找
        paths.sort(String::compareTo);
        return paths;
    }

    /**
     * 导入物料 Excel（仅新增；与已有物料重复的行跳过并计入失败明细）
     * @param inputStream 上传文件输入流
     * @return 成功数与失败明细
     */
    @Override
    @Transactional
    public MaterialImportResult importMaterial(InputStream inputStream) {
        //读取结果：数据行 + 每行真实 Excel 行号（表头占第 1 行）
        List<MaterialImportRow> rows = new ArrayList<>();
        List<Integer> rowNums = new ArrayList<>();
        try {
            EasyExcel.read(inputStream)
                    //按导入行对象解析，表头按名称匹配（列顺序可调整）
                    .head(MaterialImportRow.class)
                    //只读取第一张工作表
                    .sheet(0)
                    //第一行为表头，数据从第二行开始
                    .headRowNumber(1)
                    .registerReadListener(new AnalysisEventListener<MaterialImportRow>() {
                        @Override
                        public void invoke(MaterialImportRow data, AnalysisContext context) {
                            //收集数据行
                            rows.add(data);
                            //getRowIndex() 为 0 基的绝对行下标，+1 后与 Excel 行号一致（空行被跳过后仍准确）
                            rowNums.add(context.readRowHolder().getRowIndex() + 1);
                        }

                        @Override
                        public void doAfterAllAnalysed(AnalysisContext context) {
                            //读取完成，无需额外处理
                        }
                    })
                    .doRead();
        } catch (Exception e) {
            //非 Excel、文件损坏等解析异常，转成可读提示
            throw new RuntimeException("Excel 解析失败，请使用导入模板填写后重试");
        }
        //没有任何数据行
        if (rows.isEmpty()) {
            throw new RuntimeException("导入文件没有数据，请填写模板后重试");
        }
        //超过单次上限，整批拒绝（避免误传大文件长时间占用事务）
        if (rows.size() > 2000) {
            throw new RuntimeException("单次最多导入 " + 2000 + " 行，请拆分文件后重试");
        }
        //所有行都没有物料名称，说明上传的不是模板格式的文件
        boolean hasMaterialName = false;
        for (MaterialImportRow row : rows) {
            //任意一行有名称即视为模板格式正确
            if (StringUtils.hasText(row.getMaterialName())) {
                hasMaterialName = true;
                break;
            }
        }
        //没有识别到名称列，直接拒绝，避免返回一长串无意义的失败行
        if (!hasMaterialName) {
            throw new RuntimeException("未识别到「物料名称」列，请下载导入模板后填写");
        }

        //查询全部分类，用于“所属分类”逐个比对匹配
        List<MaterialCategory> allCategories = materialCategoryMapper.selectList(null);

        //去重集合：名称|规格|单位|分类ID（与库中已有或文件内前面出现的物料重复则跳过）
        Set<String> duplicateKeys = new HashSet<>();
        //只查去重需要的 4 列，避免把整表数据读进内存
        List<Material> existingMaterials = materialMapper.selectList(new LambdaQueryWrapper<Material>()
                .select(Material::getMaterialName, Material::getSpec, Material::getUnit, Material::getCategoryId));
        for (Material item : existingMaterials) {
            duplicateKeys.add((item.getMaterialName() == null ? "" : item.getMaterialName()) + "|"
                    + (item.getSpec() == null ? "" : item.getSpec()) + "|"
                    + (item.getUnit() == null ? "" : item.getUnit()) + "|"
                    + (item.getCategoryId() == null ? "" : item.getCategoryId()));
        }

        //导入结果
        MaterialImportResult result = new MaterialImportResult();

        //逐行校验并入库
        for (int i = 0; i < rows.size(); i++) {
            //当前导入行
            MaterialImportRow row = rows.get(i);
            //当前行号（表头为第 1 行）
            int rowNum = rowNums.get(i);

            //去掉各字段首尾空格，空串统一转 null，便于后续判空
            String materialName = StringUtils.hasText(row.getMaterialName()) ? row.getMaterialName().trim() : null;
            String spec = StringUtils.hasText(row.getSpec()) ? row.getSpec().trim() : null;
            String unit = StringUtils.hasText(row.getUnit()) ? row.getUnit().trim() : null;
            String categoryPath = StringUtils.hasText(row.getCategoryPath()) ? row.getCategoryPath().trim() : null;
            String keyFlagText = StringUtils.hasText(row.getKeyFlag()) ? row.getKeyFlag().trim() : null;
            String taxRateText = StringUtils.hasText(row.getTaxRate()) ? row.getTaxRate().trim() : null;
            String inspectRequirement = StringUtils.hasText(row.getInspectRequirement())
                    ? row.getInspectRequirement().trim() : null;
            String remark = StringUtils.hasText(row.getRemark()) ? row.getRemark().trim() : null;

            //整行为空视为空行，直接跳过（不计入失败）
            if (materialName == null && spec == null && unit == null && categoryPath == null
                    && keyFlagText == null && taxRateText == null && inspectRequirement == null && remark == null) {
                continue;
            }

            //失败原因（为 null 表示校验通过）
            String reason = null;

            //1.物料名称必填且不超过 200 字
            if (materialName == null) {
                reason = "物料名称不能为空";
            } else if (materialName.length() > 200) {
                reason = "物料名称不能超过 200 个字符";
            }

            //2.计量单位必填且不超过 20 字
            if (reason == null && unit == null) {
                reason = "计量单位不能为空";
            } else if (reason == null && unit.length() > 20) {
                reason = "计量单位不能超过 20 个字符";
            }

            //3.规格型号长度校验
            if (reason == null && spec != null && spec.length() > 255) {
                reason = "规格型号不能超过 255 个字符";
            }

            //4.所属分类必填，且必须匹配到启用状态的末级分类
            MaterialCategory category = null;
            if (reason == null && categoryPath == null) {
                reason = "所属分类不能为空";
            }
            if (reason == null) {
                //全角斜杠转半角，按 / 拆分（每段去首尾空格）
                String[] parts = categoryPath.replace('／', '/').split("/");
                if (parts.length == 1) {
                    //只填一段：按分类名称匹配，同名多个则要求改填全路径
                    String leafName = parts[0].trim();
                    for (MaterialCategory item : allCategories) {
                        if (!leafName.equals(item.getCategoryName().trim())) {
                            continue;
                        }
                        if (category != null) {
                            reason = "分类名称不唯一，请填写分类全路径";
                            break;
                        }
                        category = item;
                    }
                } else {
                    //多段：从根分类逐级向下匹配
                    Long parentId = 0L;
                    for (String part : parts) {
                        MaterialCategory matched = null;
                        for (MaterialCategory item : allCategories) {
                            if (parentId.equals(item.getParentId()) && part.trim().equals(item.getCategoryName().trim())) {
                                matched = item;
                                break;
                            }
                        }
                        if (matched == null) {
                            category = null;
                            break;
                        }
                        category = matched;
                        parentId = matched.getMaterialCategoryId();
                    }
                }
                //匹配不到提示从模板“可用分类”页复制
                if (reason == null && category == null) {
                    reason = "所属分类不存在，请从「可用分类」页复制末级分类全路径";
                }
                //分类必须启用
                if (reason == null && !"ENABLE".equals(category.getStatus())) {
                    reason = "所属分类已停用，不允许挂靠物料";
                }
                //存在下级说明不是末级分类
                if (reason == null) {
                    for (MaterialCategory item : allCategories) {
                        if (category.getMaterialCategoryId().equals(item.getParentId())) {
                            reason = "所属分类不是末级分类，请填写末级分类";
                            break;
                        }
                    }
                }
            }

            //5.关键件：是/否，空按否处理
            Integer isKeyMaterial = 0;
            if (reason == null && keyFlagText != null) {
                if ("是".equals(keyFlagText) || "1".equals(keyFlagText) || "Y".equalsIgnoreCase(keyFlagText)) {
                    //是、1、Y 都视为关键件
                    isKeyMaterial = 1;
                } else if ("否".equals(keyFlagText) || "0".equals(keyFlagText) || "N".equalsIgnoreCase(keyFlagText)) {
                    //否、0、N 都视为普通件
                    isKeyMaterial = 0;
                } else {
                    //其他值无法识别
                    reason = "关键件只能填写「是」或「否」";
                }
            }

            //6.默认税率：0~100，空默认 13
            BigDecimal taxRate = new BigDecimal("13");
            if (reason == null && taxRateText != null) {
                //兼容 13% 这种带百分号的写法
                String taxValue = taxRateText.endsWith("%")
                        ? taxRateText.substring(0, taxRateText.length() - 1).trim() : taxRateText;
                try {
                    //按数字解析
                    taxRate = new BigDecimal(taxValue);
                    //范围校验（与手工新增一致）
                    if (taxRate.compareTo(BigDecimal.ZERO) < 0 || taxRate.compareTo(new BigDecimal("100")) > 0) {
                        reason = "默认税率必须在 0~100 之间";
                    }
                } catch (NumberFormatException e) {
                    //非数字
                    reason = "默认税率需为 0~100 的数字";
                }
            }

            //7.关键件必须填写检验要求
            if (reason == null && isKeyMaterial == 1 && inspectRequirement == null) {
                reason = "关键件物料必须填写检验要求";
            }
            //检验要求与备注长度校验
            if (reason == null && inspectRequirement != null && inspectRequirement.length() > 500) {
                reason = "检验要求不能超过 500 个字符";
            }
            if (reason == null && remark != null && remark.length() > 500) {
                reason = "备注不能超过 500 个字符";
            }

            //8.重复校验：库中已有或文件内前面已出现相同物料
            if (reason == null) {
                //去重 key：名称|规格|单位|分类ID（null 统一按空串处理）
                String duplicateKey = (materialName == null ? "" : materialName) + "|"
                        + (spec == null ? "" : spec) + "|"
                        + (unit == null ? "" : unit) + "|"
                        + (category.getMaterialCategoryId() == null ? "" : category.getMaterialCategoryId());
                //add 返回 false 说明该物料已存在，跳过
                if (!duplicateKeys.add(duplicateKey)) {
                    reason = "已存在相同物料（名称+规格+单位+分类），已跳过";
                }
            }

            //校验失败：记录明细，继续处理下一行（失败行不入库）
            if (reason != null) {
                result.getFailList().add(new MaterialImportResult.FailItem(
                        rowNum, materialName == null ? "" : materialName, reason));
                continue;
            }

            //9.组装物料，复用新增逻辑（编码生成、分类状态、字段规整等口径与手工新增一致）
            Material material = new Material();
            //物料名称
            material.setMaterialName(materialName);
            //规格型号
            material.setSpec(spec);
            //计量单位
            material.setUnit(unit);
            //所属分类（已校验为启用末级分类）
            material.setCategoryId(category.getMaterialCategoryId());
            //是否关键件
            material.setIsKeyMaterial(isKeyMaterial);
            //默认税率
            material.setDefaultTaxRate(taxRate);
            //非关键件不保留检验要求
            material.setInspectRequirement(isKeyMaterial == 1 ? inspectRequirement : "");
            //备注
            material.setRemark(remark);
            try {
                //入库（编码由系统生成）
                insertMaterial(material);
                //成功数 +1
                result.setSuccessCount(result.getSuccessCount() + 1);
            } catch (RuntimeException e) {
                //入库失败（如编码冲突重试仍失败），记录该行原因
                result.getFailList().add(new MaterialImportResult.FailItem(
                        rowNum, materialName == null ? "" : materialName, e.getMessage()));
            }
        }

        //失败数 = 明细条数
        result.setFailCount(result.getFailList().size());
        return result;
    }

    /**
     * 根据ID查询物料详情
     * @param materialId 物料ID
     * @return 物料信息
     */
    @Override
    public Material selectMaterialById(Long materialId) {
        //按主键查询物料
        Material material = materialMapper.selectById(materialId);
        //查不到说明物料不存在
        if (material == null) {
            //抛出不存在提示
            throw new RuntimeException("物料不存在");
        }
        //查询全部分类，用于构建分类路径
        List<MaterialCategory> allCategories = materialCategoryMapper.selectList(null);
        //创建 id -> 分类 的映射表，方便按ID快速取分类
        Map<Long, MaterialCategory> categoryMap = new HashMap<>(allCategories.size());
        //遍历全部分类，写入映射表
        for (MaterialCategory category : allCategories) {
            //key=分类ID，value=分类对象
            categoryMap.put(category.getMaterialCategoryId(), category);
        }
        //按物料的分类ID取出分类
        MaterialCategory category = categoryMap.get(material.getCategoryId());
        //分类存在才填充分类信息
        if (category != null) {
            //存放从根分类到当前分类的名称（按根 -> 子顺序）
            List<String> names = new ArrayList<>();
            //从当前分类开始向上回溯
            MaterialCategory cursor = category;
            //循环保险：最多回溯 10 层，防止脏数据成环导致死循环
            int guard = 0;
            //cursor 为空或达到层级上限时结束
            while (cursor != null && guard++ < 10) {
                //把当前分类名称插入到列表头部，保证最终顺序是根 -> 子
                names.add(0, cursor.getCategoryName());
                //取出当前分类的上级ID
                Long parentId = cursor.getParentId();
                //上级为 0 或空表示已到根分类，结束回溯
                if (parentId == null || parentId == 0) {
                    break;
                }
                //继续向上查找上级分类
                cursor = categoryMap.get(parentId);
            }
            //设置分类名称（叶子分类名）
            material.setCategoryName(category.getCategoryName());
            //设置分类全路径，如：金属件 / 五金标准件 / 螺丝
            material.setCategoryPath(String.join(" / ", names));
        }
        //返回物料详情
        return material;
    }

    /**
     * 新增物料（编码由系统生成）
     * @param material 物料信息
     * @return 影响行数
     */
    @Override
    public int insertMaterial(Material material) {
        //校验物料名称必填
        if (!StringUtils.hasText(material.getMaterialName())) {
            //名称为空则拦截
            throw new RuntimeException("物料名称不能为空");
        }
        //校验计量单位必填
        if (!StringUtils.hasText(material.getUnit())) {
            //单位为空则拦截
            throw new RuntimeException("计量单位不能为空");
        }
        //校验物料分类必填
        if (material.getCategoryId() == null) {
            //未选择分类则拦截
            throw new RuntimeException("物料分类不能为空");
        }
        //去掉名称首尾空格
        material.setMaterialName(material.getMaterialName().trim());
        //去掉单位首尾空格
        material.setUnit(material.getUnit().trim());
        //规格型号有值时才去空格
        if (StringUtils.hasText(material.getSpec())) {
            //去掉规格型号首尾空格
            material.setSpec(material.getSpec().trim());
        }

        //按分类ID查询分类
        MaterialCategory category = materialCategoryMapper.selectById(material.getCategoryId());
        //分类必须存在
        if (category == null) {
            //分类不存在则拦截
            throw new RuntimeException("物料分类不存在");
        }
        //停用分类下不允许新增物料
        if (!"ENABLE".equals(category.getStatus())) {
            //分类已停用则拦截
            throw new RuntimeException("分类已停用，不允许挂靠物料");
        }

        //未传关键件标识时按非关键件处理
        if (material.getIsKeyMaterial() == null) {
            //默认非关键件
            material.setIsKeyMaterial(0);
        }
        //关键件需要校验检验要求
        if (material.getIsKeyMaterial() == 1) {
            //检验要求必填
            if (!StringUtils.hasText(material.getInspectRequirement())) {
                //未填写检验要求则拦截
                throw new RuntimeException("关键件物料必须填写检验要求");
            }
            //去掉检验要求首尾空格
            material.setInspectRequirement(material.getInspectRequirement().trim());
        } else {
            //非关键件清空检验要求，避免残留旧值
            material.setInspectRequirement("");
        }

        //取出默认税率
        BigDecimal taxRate = material.getDefaultTaxRate();
        //税率不为空时校验范围（0~100）
        if (taxRate != null && (taxRate.compareTo(BigDecimal.ZERO) < 0 || taxRate.compareTo(new BigDecimal("100")) > 0)) {
            //超出范围则拦截
            throw new RuntimeException("默认税率必须在 0~100 之间");
        }

        //生成物料编码：MAT + 短UUID（8位），与供应商编码规则一致
        material.setMaterialCode("MAT" + UUID.randomUUID().toString().replace("-", "").substring(0, 8));
        //写入物料；UUID 碰撞概率极低，仍冲突时重新生成，最多重试 3 次
        for (int attempt = 0; ; attempt++) {
            //尝试插入
            try {
                //create_time 由数据库默认值写入，实体不赋值
                return materialMapper.insert(material);
            } catch (DuplicateKeyException e) {
                //已重试 3 次仍冲突则提示
                if (attempt >= 2) {
                    //抛出冲突提示
                    throw new RuntimeException("物料编码生成冲突，请重试");
                }
                //重新生成编码后进入下一次循环
                material.setMaterialCode("MAT" + UUID.randomUUID().toString().replace("-", "").substring(0, 8));
            }
        }
    }

    /**
     * 修改物料（编码不允许修改）
     * @param material 物料信息
     * @return 影响行数
     */
    @Override
    public int updateMaterial(Material material) {
        //根据ID查询原记录；ID为空时不查库，直接按不存在处理
        Material old = material.getMaterialId() == null ? null : materialMapper.selectById(material.getMaterialId());
        //查不到说明物料不存在
        if (old == null) {
            //抛出不存在提示
            throw new RuntimeException("物料不存在");
        }
        //校验物料名称必填
        if (!StringUtils.hasText(material.getMaterialName())) {
            //名称为空则拦截
            throw new RuntimeException("物料名称不能为空");
        }
        //校验计量单位必填
        if (!StringUtils.hasText(material.getUnit())) {
            //单位为空则拦截
            throw new RuntimeException("计量单位不能为空");
        }
        //校验物料分类必填
        if (material.getCategoryId() == null) {
            //未选择分类则拦截
            throw new RuntimeException("物料分类不能为空");
        }
        //去掉名称首尾空格
        material.setMaterialName(material.getMaterialName().trim());
        //去掉单位首尾空格
        material.setUnit(material.getUnit().trim());
        //规格型号有值时才去空格
        if (StringUtils.hasText(material.getSpec())) {
            //去掉规格型号首尾空格
            material.setSpec(material.getSpec().trim());
        }

        //编码不允许修改：置空后 updateById 不会更新该列
        material.setMaterialCode(null);

        //分类与原来不一致时才校验新分类
        if (!material.getCategoryId().equals(old.getCategoryId())) {
            //按新分类ID查询分类
            MaterialCategory category = materialCategoryMapper.selectById(material.getCategoryId());
            //分类必须存在
            if (category == null) {
                //分类不存在则拦截
                throw new RuntimeException("物料分类不存在");
            }
            //停用分类下不允许挂靠物料
            if (!"ENABLE".equals(category.getStatus())) {
                //分类已停用则拦截
                throw new RuntimeException("分类已停用，不允许挂靠物料");
            }
        }

        //未传关键件标识时按非关键件处理
        if (material.getIsKeyMaterial() == null) {
            //默认非关键件
            material.setIsKeyMaterial(0);
        }
        //关键件需要校验检验要求
        if (material.getIsKeyMaterial() == 1) {
            //检验要求必填
            if (!StringUtils.hasText(material.getInspectRequirement())) {
                //未填写检验要求则拦截
                throw new RuntimeException("关键件物料必须填写检验要求");
            }
            //去掉检验要求首尾空格
            material.setInspectRequirement(material.getInspectRequirement().trim());
        } else {
            //非关键件清空检验要求，避免残留旧值
            material.setInspectRequirement("");
        }

        //取出默认税率
        BigDecimal taxRate = material.getDefaultTaxRate();
        //税率不为空时校验范围（0~100）
        if (taxRate != null && (taxRate.compareTo(BigDecimal.ZERO) < 0 || taxRate.compareTo(new BigDecimal("100")) > 0)) {
            //超出范围则拦截
            throw new RuntimeException("默认税率必须在 0~100 之间");
        }

        //执行更新（create_time 保持原值不动）
        return materialMapper.updateById(material);
    }

    /**
     * 批量删除物料（物理删除，删除后不可恢复）
     * @param materialIds 物料ID数组
     * @return 影响行数
     */
    @Override
    public int deleteMaterialByIds(Long[] materialIds) {
        //数组为空或长度为 0 时直接返回
        if (materialIds == null || materialIds.length == 0) {
            //没有需要删除的数据，返回 0 行
            return 0;
        }
        //后续价目表/订单明细开发后，在此补充删除前的引用校验
        //按ID批量物理删除
        return materialMapper.deleteBatchIds(Arrays.asList(materialIds));
    }
}
