package com.fast.srm.service;

import com.fast.srm.domain.MaterialCategory;

import java.util.List;

/**
 * 物料分类 service接口
 */
public interface IMaterialCategoryService {
    /**
     * 查询物料分类列表（平铺，支持名称与状态筛选）
     * @param materialCategory 查询参数
     * @return 分类列表
     */
    List<MaterialCategory> selectMaterialCategoryList(MaterialCategory materialCategory);

    /**
     * 根据ID查询物料分类详情
     * @param materialCategoryId 分类ID
     * @return 分类信息
     */
    MaterialCategory selectMaterialCategoryById(Long materialCategoryId);

    /**
     * 新增物料分类（层级由后端计算）
     * @param materialCategory 分类信息
     * @return 影响行数
     */
    int insertMaterialCategory(MaterialCategory materialCategory);

    /**
     * 修改物料分类（含调整上级、状态级联、子孙层级级联）
     * @param materialCategory 分类信息
     * @return 影响行数
     */
    int updateMaterialCategory(MaterialCategory materialCategory);

    /**
     * 删除物料分类（存在下级分类时不允许删除）
     * @param materialCategoryId 分类ID
     * @return 影响行数
     */
    int deleteMaterialCategoryById(Long materialCategoryId);

    /**
     * 批量保存拖拽排序（含调整上级）
     * @param list 待保存的分类列表（id + parentId + sort）
     * @return 影响行数
     */
    int updateMaterialCategorySort(List<MaterialCategory> list);
}
