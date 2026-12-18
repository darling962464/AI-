package com.fast.srm.controller;

import com.fast.srm.domain.MaterialCategory;
import com.fast.srm.service.IMaterialCategoryService;
import com.fast.system.controller.BaseController;
import com.fast.system.domain.AjaxResult;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 物料分类
 */
@RestController
@RequestMapping("/srm/materialCategory")
public class MaterialCategoryController extends BaseController {
    @Resource
    private IMaterialCategoryService materialCategoryService;

    /**
     * 查询物料分类列表（平铺，树由前端构建）
     */
    @GetMapping("/selectMaterialCategoryList")
    public AjaxResult selectMaterialCategoryList(MaterialCategory materialCategory) {
        return success(materialCategoryService.selectMaterialCategoryList(materialCategory));
    }

    /**
     * 根据ID查询物料分类详情
     */
    @GetMapping("/selectMaterialCategoryById/{materialCategoryId}")
    public AjaxResult selectMaterialCategoryById(@PathVariable Long materialCategoryId) {
        return success(materialCategoryService.selectMaterialCategoryById(materialCategoryId));
    }

    /**
     * 新增物料分类
     */
    @PostMapping("/insertMaterialCategory")
    public AjaxResult insertMaterialCategory(@RequestBody MaterialCategory materialCategory) {
        return toAjax(materialCategoryService.insertMaterialCategory(materialCategory));
    }

    /**
     * 修改物料分类
     */
    @PutMapping("/updateMaterialCategory")
    public AjaxResult updateMaterialCategory(@RequestBody MaterialCategory materialCategory) {
        return toAjax(materialCategoryService.updateMaterialCategory(materialCategory));
    }

    /**
     * 删除物料分类
     */
    @DeleteMapping("/deleteMaterialCategoryById/{materialCategoryId}")
    public AjaxResult deleteMaterialCategoryById(@PathVariable Long materialCategoryId) {
        return toAjax(materialCategoryService.deleteMaterialCategoryById(materialCategoryId));
    }

    /**
     * 批量保存拖拽排序（含调整上级）
     */
    @PutMapping("/updateMaterialCategorySort")
    public AjaxResult updateMaterialCategorySort(@RequestBody List<MaterialCategory> list) {
        return toAjax(materialCategoryService.updateMaterialCategorySort(list));
    }
}
