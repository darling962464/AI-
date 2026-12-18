package com.fast.srm.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fast.srm.domain.Material;
import com.fast.srm.domain.MaterialCategory;
import com.fast.srm.mapper.MaterialCategoryMapper;
import com.fast.srm.mapper.MaterialMapper;
import com.fast.srm.service.IMaterialCategoryService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 物料分类 service实现方法
 */
@Service
public class MaterialCategoryServiceImpl implements IMaterialCategoryService {
    @Resource
    private MaterialCategoryMapper materialCategoryMapper;

    @Resource
    private MaterialMapper materialMapper;

    //启用状态
    private static final String STATUS_ENABLE = "ENABLE";
    //停用状态
    private static final String STATUS_DISABLE = "DISABLE";

    /**
     * 查询物料分类列表（平铺，支持名称与状态筛选）
     * @param query 查询参数
     * @return 分类列表
     */
    @Override
    public List<MaterialCategory> selectMaterialCategoryList(MaterialCategory query) {
        //名称筛选：有值就去空格作为模糊条件，无值传 null 让 like 条件不生效
        String categoryName = StringUtils.hasText(query.getCategoryName()) ? query.getCategoryName().trim() : null;
        //查询分类列表
        return materialCategoryMapper.selectList(new LambdaQueryWrapper<MaterialCategory>()
                //分类名称模糊匹配（categoryName 为 null 时该条件不生效）
                .like(categoryName != null, MaterialCategory::getCategoryName, categoryName)
                //状态精确匹配（status 为空时该条件不生效）
                .eq(StringUtils.hasText(query.getStatus()), MaterialCategory::getStatus, query.getStatus())
                //按排序值升序（前端构树时同级节点顺序即数组顺序）
                .orderByAsc(MaterialCategory::getSort));
    }

    /**
     * 根据ID查询物料分类详情
     * @param materialCategoryId 分类ID
     * @return 分类信息
     */
    @Override
    public MaterialCategory selectMaterialCategoryById(Long materialCategoryId) {
        return materialCategoryMapper.selectById(materialCategoryId);
    }

    /**
     * 新增物料分类（层级由后端计算）
     * @param category 分类信息
     * @return 影响行数
     */
    @Override
    public int insertMaterialCategory(MaterialCategory category) {
        //名称必填，拦截 null、空串、纯空格
        if (!StringUtils.hasText(category.getCategoryName())) {
            throw new RuntimeException("分类名称不能为空");
        }
        //去掉首尾空格，避免" 螺丝"和"螺丝"绕过多名校验
        category.setCategoryName(category.getCategoryName().trim());
        //上级为空按根分类处理，parentId 统一转为 0
        Long parentId = category.getParentId() == null ? 0L : category.getParentId();
        //把兜底后的上级写回实体
        category.setParentId(parentId);
        //根分类层级固定为 1
        if (parentId == 0) {
            category.setCategoryLevel(1);
        } else {
            //查询上级分类
            MaterialCategory parent = materialCategoryMapper.selectById(parentId);
            //上级必须存在，防止并发删除后新增或接口乱传
            if (parent == null) {
                throw new RuntimeException("上级分类不存在");
            }
            //停用分类下不允许新增下级
            if (!STATUS_ENABLE.equals(parent.getStatus())) {
                throw new RuntimeException("上级分类已停用，不允许新增下级分类");
            }
            //上级已经到了第 3 级，不能再往下加
            if (parent.getCategoryLevel() >= 3) {
                throw new RuntimeException("分类最多支持 3 级");
            }
            //子级层级 = 上级层级 + 1
            category.setCategoryLevel(parent.getCategoryLevel() + 1);
        }
        //同级重名校验：同一上级下不允许同名
        Long count = materialCategoryMapper.selectCount(new LambdaQueryWrapper<MaterialCategory>()
                //限定同一上级下
                .eq(MaterialCategory::getParentId, parentId)
                //分类名称相同
                .eq(MaterialCategory::getCategoryName, category.getCategoryName()));
        //已存在同名分类则拦截
        if (count > 0) {
            throw new RuntimeException("同级分类名称已存在");
        }
        //默认状态为启用（数据库默认值只对 null 生效，这里同时兜住空串）
        if (!StringUtils.hasText(category.getStatus())) {
            category.setStatus(STATUS_ENABLE);
        }
        //写入分类（sort 未传时由数据库默认值 0 兜底）
        return materialCategoryMapper.insert(category);
    }

    /**
     * 修改物料分类（含调整上级、状态级联、子孙层级级联）
     * @param category 分类信息
     * @return 影响行数
     */
    @Override
    @Transactional
    public int updateMaterialCategory(MaterialCategory category) {
        //查出原记录（ID 为空时同样查不到）
        MaterialCategory old = materialCategoryMapper.selectById(category.getMaterialCategoryId());
        //查不到说明分类不存在
        if (old == null) {
            throw new RuntimeException("分类不存在");
        }
        //名称必填，拦截 null、空串、纯空格
        if (!StringUtils.hasText(category.getCategoryName())) {
            throw new RuntimeException("分类名称不能为空");
        }
        //去掉首尾空格，避免绕过多名校验
        category.setCategoryName(category.getCategoryName().trim());
        //上级未传时保持原上级
        Long newParentId = category.getParentId() == null ? old.getParentId() : category.getParentId();
        //状态未传时保持原状态
        String newStatus = StringUtils.hasText(category.getStatus()) ? category.getStatus() : old.getStatus();
        //默认层级取原层级，上级变更时再重新计算
        int newLevel = old.getCategoryLevel();

        //上级发生变更：防环、计算新层级、校验子树深度
        if (!newParentId.equals(old.getParentId())) {
            //从新上级开始向上查祖先
            Long cursor = newParentId;
            //循环次数保险，防止脏数据成环导致死循环
            int guard = 0;
            //最多向上走 3 步（分类最多 3 级）
            while (cursor != null && cursor != 0 && guard++ <= 3) {
                //经过当前节点，说明新上级是自身或其下级
                if (cursor.equals(old.getMaterialCategoryId())) {
                    throw new RuntimeException("上级分类不能选择自身或其下级");
                }
                //查询当前祖先节点
                MaterialCategory node = materialCategoryMapper.selectById(cursor);
                //继续向上，到根则结束
                cursor = node == null ? 0L : node.getParentId();
            }
            //计算新层级
            if (newParentId == 0) {
                //移到根分类，层级固定为 1
                newLevel = 1;
            } else {
                //查询新上级分类
                MaterialCategory parent = materialCategoryMapper.selectById(newParentId);
                //上级必须存在
                if (parent == null) {
                    throw new RuntimeException("上级分类不存在");
                }
                //不允许调整到停用分类下
                if (!STATUS_ENABLE.equals(parent.getStatus())) {
                    throw new RuntimeException("上级分类已停用，不允许调整到该分类下");
                }
                //新上级已到第 3 级，不能再挂下级
                if (parent.getCategoryLevel() >= 3) {
                    throw new RuntimeException("分类最多支持 3 级");
                }
                //新层级 = 新上级层级 + 1
                newLevel = parent.getCategoryLevel() + 1;
            }
            //原子树深度（节点自身算 1 层）：分类最多 3 级，查子级、孙级两轮即可
            int depth = 1;
            //第一轮：查询当前节点的直接子级
            List<MaterialCategory> children = materialCategoryMapper.selectList(new LambdaQueryWrapper<MaterialCategory>()
                    //父级为当前节点
                    .eq(MaterialCategory::getParentId, old.getMaterialCategoryId()));
            //有子级才需要继续查孙级
            if (!children.isEmpty()) {
                //有子级，深度至少 2
                depth = 2;
                //存放子级ID
                List<Long> childIds = new ArrayList<>(children.size());
                //逐个取出子级ID
                for (MaterialCategory child : children) {
                    childIds.add(child.getMaterialCategoryId());
                }
                //第二轮：孙级数量（父级在子级ID集合内）
                Long grandchildCount = materialCategoryMapper.selectCount(new LambdaQueryWrapper<MaterialCategory>()
                        //父级属于子级ID集合
                        .in(MaterialCategory::getParentId, childIds));
                //有孙级，深度为 3
                if (grandchildCount > 0) {
                    depth = 3;
                }
            }
            //平移后整棵子树不能超过 3 级
            if (newLevel + depth - 1 > 3) {
                throw new RuntimeException("调整后分类层级将超过 3 级");
            }
        }

        //由停用改为启用时，上级必须启用
        if (STATUS_ENABLE.equals(newStatus) && STATUS_DISABLE.equals(old.getStatus()) && newParentId != 0) {
            //查询上级当前状态
            MaterialCategory parent = materialCategoryMapper.selectById(newParentId);
            //上级仍停用则不允许启用
            if (parent != null && !STATUS_ENABLE.equals(parent.getStatus())) {
                throw new RuntimeException("请先启用上级分类");
            }
        }
        //同级重名校验（排除自身）
        Long count = materialCategoryMapper.selectCount(new LambdaQueryWrapper<MaterialCategory>()
                //限定同一上级下
                .eq(MaterialCategory::getParentId, newParentId)
                //分类名称相同
                .eq(MaterialCategory::getCategoryName, category.getCategoryName())
                //排除当前记录自身
                .ne(MaterialCategory::getMaterialCategoryId, category.getMaterialCategoryId()));
        //已存在同名分类则拦截
        if (count > 0) {
            throw new RuntimeException("同级分类名称已存在");
        }

        //写入最新上级（sort 未传时 updateById 忽略该字段，数据库保持原值）
        category.setParentId(newParentId);
        //写入最新状态
        category.setStatus(newStatus);
        //写入重新计算的层级
        category.setCategoryLevel(newLevel);
        //执行更新
        int rows = materialCategoryMapper.updateById(category);

        //子孙级联：层级按差值平移；父分类由启用改停用时一并停用（最多子级、孙级两轮）
        //层级差：正数整体下沉、负数整体上移、0 表示层级未变
        int delta = newLevel - old.getCategoryLevel();
        //是否发生了启用改停用
        boolean deactivate = STATUS_DISABLE.equals(newStatus) && STATUS_ENABLE.equals(old.getStatus());
        //层级有变化或需要停用时才查子孙
        if (delta != 0 || deactivate) {
            //第一轮：查询直接子级
            List<MaterialCategory> children = materialCategoryMapper.selectList(new LambdaQueryWrapper<MaterialCategory>()
                    //父级为当前节点
                    .eq(MaterialCategory::getParentId, old.getMaterialCategoryId()));
            //待更新的子孙列表，先放入子级
            List<MaterialCategory> descendants = new ArrayList<>(children);
            //有子级才需要查孙级
            if (!children.isEmpty()) {
                //存放子级ID
                List<Long> childIds = new ArrayList<>(children.size());
                //逐个取出子级ID
                for (MaterialCategory child : children) {
                    childIds.add(child.getMaterialCategoryId());
                }
                //第二轮：加入孙级（父级在子级ID集合内）
                descendants.addAll(materialCategoryMapper.selectList(new LambdaQueryWrapper<MaterialCategory>()
                        //父级属于子级ID集合
                        .in(MaterialCategory::getParentId, childIds)));
            }
            //逐条更新子孙的层级与状态
            for (MaterialCategory node : descendants) {
                //层级按差值平移
                if (delta != 0) {
                    node.setCategoryLevel(node.getCategoryLevel() + delta);
                }
                //父分类停用时一并停用
                if (deactivate) {
                    node.setStatus(STATUS_DISABLE);
                }
                //写回该子孙
                materialCategoryMapper.updateById(node);
            }
        }
        //返回主记录影响行数
        return rows;
    }

    /**
     * 删除物料分类（存在下级分类或物料引用时不允许删除）
     * @param materialCategoryId 分类ID
     * @return 影响行数
     */
    @Override
    public int deleteMaterialCategoryById(Long materialCategoryId) {
        //存在下级分类不允许删除
        Long childCount = materialCategoryMapper.selectCount(new LambdaQueryWrapper<MaterialCategory>()
                //父级为当前节点
                .eq(MaterialCategory::getParentId, materialCategoryId));
        //有下级分类则拦截删除
        if (childCount > 0) {
            throw new RuntimeException("存在下级分类，不允许删除");
        }
        //存在物料引用不允许删除
        Long materialCount = materialMapper.selectCount(new LambdaQueryWrapper<Material>()
                //分类为当前节点
                .eq(Material::getCategoryId, materialCategoryId));
        //有物料引用则拦截删除
        if (materialCount > 0) {
            throw new RuntimeException("该分类下存在物料，不允许删除");
        }
        return materialCategoryMapper.deleteById(materialCategoryId);
    }

    /**
     * 批量保存拖拽排序（含调整上级）
     * @param list 待保存的分类列表（id + parentId + sort）
     * @return 影响行数
     */
    @Override
    @Transactional
    public int updateMaterialCategorySort(List<MaterialCategory> list) {
        //空列表直接返回
        if (list == null || list.isEmpty()) {
            return 0;
        }
        //累计影响行数
        int rows = 0;
        //逐条处理
        for (MaterialCategory item : list) {
            //查出原记录
            MaterialCategory old = materialCategoryMapper.selectById(item.getMaterialCategoryId());
            //查不到说明分类已被删除
            if (old == null) {
                throw new RuntimeException("分类不存在");
            }
            //组装待更新实体（只写 id + 排序）
            MaterialCategory upd = new MaterialCategory();
            //主键
            upd.setMaterialCategoryId(old.getMaterialCategoryId());
            //排序：未传时保持原值
            upd.setSort(item.getSort() == null ? old.getSort() : item.getSort());
            //上级未变化：只更新排序
            if (item.getParentId() == null || item.getParentId().equals(old.getParentId())) {
                rows += materialCategoryMapper.updateById(upd);
                continue;
            }
            //上级变化：补齐名称/状态后复用现成的校验与层级级联逻辑
            upd.setParentId(item.getParentId());
            upd.setCategoryName(old.getCategoryName());
            upd.setStatus(old.getStatus());
            rows += this.updateMaterialCategory(upd);
        }
        //返回累计影响行数
        return rows;
    }
}
