package com.fast.srm.domain;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 物料导入结果（非数据库实体）
 * 由 Service 返回，Controller 拆分后平铺到 AjaxResult 顶层
 */
@Data
public class MaterialImportResult {
    //成功导入条数
    private int successCount;

    //失败条数（含重复跳过的行）
    private int failCount;

    //失败明细（行号 + 名称 + 原因）
    private List<FailItem> failList = new ArrayList<>();

    /**
     * 单行失败明细
     */
    @Data
    public static class FailItem {
        //Excel 行号（表头为第 1 行，数据从第 2 行开始）
        private Integer rowNum;

        //物料名称（便于在文件中定位该行）
        private String materialName;

        //失败原因
        private String reason;

        //无参构造（JSON 反序列化使用）
        public FailItem() {
        }

        //便捷构造：行号 + 名称 + 原因
        public FailItem(Integer rowNum, String materialName, String reason) {
            this.rowNum = rowNum;
            this.materialName = materialName;
            this.reason = reason;
        }
    }
}
