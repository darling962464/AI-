import request from '@/utils/request'

//查询指定供应商的附件列表
export function selectFileList(supplierId) {
  return request({
    url: '/srm/supplierFile/selectFileList/' + supplierId,
    method: 'get'
  })
}

//新增供应商附件
export function insertSupplierFile(data) {
  return request({
    url: '/srm/supplierFile/insertFile',
    method: 'post',
    data: data
  })
}

//删除供应商附件（物理删除记录与磁盘文件）
export function deleteSupplierFileByIds(fileIds) {
  return request({
    url: '/srm/supplierFile/deleteFileByIds/' + fileIds,
    method: 'delete'
  })
}
