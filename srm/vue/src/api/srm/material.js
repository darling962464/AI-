import request from '@/utils/request'

//查询物料列表
export function selectMaterialList(query) {
  return request({
    url: '/srm/material/selectMaterialList',
    method: 'get',
    params: query
  })
}

//根据物料ID查询详情
export function selectMaterialById(materialId) {
  return request({
    url: '/srm/material/selectMaterialById/' + materialId,
    method: 'get'
  })
}

//新增物料
export function insertMaterial(data) {
  return request({
    url: '/srm/material/insertMaterial',
    method: 'post',
    data: data
  })
}

//修改物料
export function updateMaterial(data) {
  return request({
    url: '/srm/material/updateMaterial',
    method: 'put',
    data: data
  })
}

//删除物料（物理删除）
export function deleteMaterialByIds(materialIds) {
  return request({
    url: '/srm/material/deleteMaterialByIds/' + materialIds,
    method: 'delete'
  })
}

//导出物料列表（按筛选条件，不分页）
export function exportMaterial(query) {
  return request({
    url: '/srm/material/exportMaterial',
    method: 'get',
    params: query,
    responseType: 'blob'
  })
}

//下载物料导入模板（xlsx）
export function downloadMaterialTemplate() {
  return request({
    url: '/srm/material/importTemplate',
    method: 'get',
    responseType: 'blob'
  })
}

//导入物料（Excel 批量新增，成功行入库、失败行返回原因）
export function importMaterial(data) {
  return request({
    url: '/srm/material/importMaterial',
    method: 'post',
    data: data,
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}
