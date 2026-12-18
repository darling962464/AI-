package com.fast.srm.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.Material;
import com.fast.srm.domain.MaterialImportResult;

import java.io.InputStream;
import java.util.List;

/**
 * 物料档案 service接口
 */
public interface IMaterialService {
    /**
     * 分页查询物料列表
     * @param page 分页对象
     * @param material 查询参数
     * @return 分页结果
     */
    Page<Material> selectMaterialList(Page<Material> page, Material material);

    /**
     * 按筛选条件查询导出数据（复用列表查询，超过 1 万行拒绝导出）
     * @param material 查询参数
     * @return 每行对应一个字符串列表，列顺序与导出表头一致
     */
    List<List<String>> selectMaterialExportData(Material material);

    /**
     * 查询启用状态的末级分类全路径（导入模板“可用分类”页使用）
     * @return 分类全路径列表，如 金属件/五金标准件/螺丝
     */
    List<String> selectMaterialImportCategoryPaths();

    /**
     * 导入物料 Excel（仅新增，与已有物料重复的行跳过并计入失败明细）
     * @param inputStream 上传文件输入流
     * @return 成功数与失败明细
     */
    MaterialImportResult importMaterial(InputStream inputStream);

    /**
     * 根据ID查询物料详情
     * @param materialId 物料ID
     * @return 物料信息
     */
    Material selectMaterialById(Long materialId);

    /**
     * 新增物料
     * @param material 物料信息
     * @return 影响行数
     */
    int insertMaterial(Material material);

    /**
     * 修改物料（编码不允许修改）
     * @param material 物料信息
     * @return 影响行数
     */
    int updateMaterial(Material material);

    /**
     * 批量删除物料（物理删除）
     * @param materialIds 物料ID数组
     * @return 影响行数
     */
    int deleteMaterialByIds(Long[] materialIds);
}
