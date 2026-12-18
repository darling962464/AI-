import request from '@/utils/request'

//查询供应商列表
export function selectSupplierList(query) {
  return request({
    url: '/srm/supplier/selectSupplierList',
    method: 'get',
    params: query
  })
}

//根据供应商ID查询详情
export function selectSupplierById(supplierId) {
  return request({
    url: '/srm/supplier/selectSupplierById/' + supplierId,
    method: 'get'
  })
}

//新增供应商
export function insertSupplier(data) {
  return request({
    url: '/srm/supplier/insertSupplier',
    method: 'post',
    data: data
  })
}

//修改供应商
export function updateSupplier(data) {
  return request({
    url: '/srm/supplier/updateSupplier',
    method: 'put',
    data: data
  })
}

//删除供应商（物理删除）
export function deleteSupplierByIds(supplierIds) {
  return request({
    url: '/srm/supplier/deleteSupplierByIds/' + supplierIds,
    method: 'delete'
  })
}

//导出供应商列表（按筛选条件，不分页）
export function exportSupplier(query) {
  return request({
    url: '/srm/supplier/exportSupplier',
    method: 'get',
    params: query,
    responseType: 'blob'
  })
}
