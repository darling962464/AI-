import request from '@/utils/request'

//查询合同列表
export function selectContractList(query) {
  return request({
    url: '/srm/contract/selectContractList',
    method: 'get',
    params: query
  })
}

//根据ID查询合同详情
export function selectContractById(contractId) {
  return request({
    url: '/srm/contract/selectContractById/' + contractId,
    method: 'get'
  })
}

//新增合同
export function insertContract(data) {
  return request({
    url: '/srm/contract/insertContract',
    method: 'post',
    data: data
  })
}

//修改合同
export function updateContract(data) {
  return request({
    url: '/srm/contract/updateContract',
    method: 'put',
    data: data
  })
}

//删除合同（物理删除）
export function deleteContractByIds(contractIds) {
  return request({
    url: '/srm/contract/deleteContractByIds/' + contractIds,
    method: 'delete'
  })
}

//由定标结果生成合同草稿
export function convertContract(data) {
  return request({
    url: '/srm/contract/convertContract',
    method: 'post',
    data: data
  })
}

//提交合同审批
export function submitContract(contractId) {
  return request({
    url: '/srm/contract/submitContract/' + contractId,
    method: 'put'
  })
}

//审批合同（通过/驳回）
export function auditContract(data) {
  return request({
    url: '/srm/contract/auditContract',
    method: 'put',
    data: data
  })
}

//登记合同签署（待签署 → 已生效）
export function registerContractSign(data) {
  return request({
    url: '/srm/contract/registerSign',
    method: 'put',
    data: data
  })
}

//终止合同（已生效 → 已终止，终止原因必填）
export function terminateContract(data) {
  return request({
    url: '/srm/contract/terminateContract',
    method: 'put',
    data: data
  })
}

//作废合同（草稿 → 已作废，作废原因必填）
export function cancelContract(data) {
  return request({
    url: '/srm/contract/cancelContract',
    method: 'put',
    data: data
  })
}
