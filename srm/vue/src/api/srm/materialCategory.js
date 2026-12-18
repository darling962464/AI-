import request from '@/utils/request'

//查询物料分类列表（平铺，树由前端构建）
export function selectMaterialCategoryList(query) {
  return request({
    url: '/srm/materialCategory/selectMaterialCategoryList',
    method: 'get',
    params: query
  })
}

//根据分类ID查询详情
export function selectMaterialCategoryById(materialCategoryId) {
  return request({
    url: '/srm/materialCategory/selectMaterialCategoryById/' + materialCategoryId,
    method: 'get'
  })
}

//新增物料分类
export function insertMaterialCategory(data) {
  return request({
    url: '/srm/materialCategory/insertMaterialCategory',
    method: 'post',
    data: data
  })
}

//修改物料分类
export function updateMaterialCategory(data) {
  return request({
    url: '/srm/materialCategory/updateMaterialCategory',
    method: 'put',
    data: data
  })
}

//删除物料分类
export function deleteMaterialCategoryById(materialCategoryId) {
  return request({
    url: '/srm/materialCategory/deleteMaterialCategoryById/' + materialCategoryId,
    method: 'delete'
  })
}

//批量保存拖拽排序（含调整上级）
export function updateMaterialCategorySort(data) {
  return request({
    url: '/srm/materialCategory/updateMaterialCategorySort',
    method: 'put',
    data: data
  })
}
