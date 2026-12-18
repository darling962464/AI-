package com.fast.srm.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fast.srm.domain.PriceList;
import com.fast.srm.service.IPriceListService;
import com.fast.system.controller.BaseController;
import com.fast.system.domain.AjaxResult;
import com.fast.system.domain.TableDataInfo;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

/**
 * 采购价目
 */
@RestController
@RequestMapping("/srm/priceList")
public class PriceListController extends BaseController {
    @Resource
    private IPriceListService priceListService;

    /**
     * 查询价目列表
     */
    @GetMapping("/selectPriceListList")
    public TableDataInfo selectPriceListList(PriceList query) {
        Page<PriceList> page = startPage();
        return getDataTable(priceListService.selectPriceListList(page, query));
    }

    /**
     * 根据ID查询价目详情
     */
    @GetMapping("/selectPriceListById/{priceId}")
    public AjaxResult selectPriceListById(@PathVariable Long priceId) {
        return success(priceListService.selectPriceListById(priceId));
    }

    /**
     * 新增价目
     */
    @PostMapping("/insertPriceList")
    public AjaxResult insertPriceList(@RequestBody PriceList priceList) {
        return toAjax(priceListService.insertPriceList(priceList));
    }

    /**
     * 修改价目
     */
    @PutMapping("/updatePriceList")
    public AjaxResult updatePriceList(@RequestBody PriceList priceList) {
        return toAjax(priceListService.updatePriceList(priceList));
    }

    /**
     * 删除价目
     */
    @DeleteMapping("/deletePriceListByIds/{priceIds}")
    public AjaxResult deletePriceListByIds(@PathVariable Long[] priceIds) {
        return toAjax(priceListService.deletePriceListByIds(priceIds));
    }
}
