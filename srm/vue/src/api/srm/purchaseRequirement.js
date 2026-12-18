import request from '@/utils/request'

//查询采购申请列表
export function selectRequirementList(query) {
  return request({
    url: '/srm/purchaseRequirement/selectRequirementList',
    method: 'get',
    params: query
  })
}

//根据ID查询采购申请详情（含明细）
export function selectRequirementById(requirementId) {
  return request({
    url: '/srm/purchaseRequirement/selectRequirementById/' + requirementId,
    method: 'get'
  })
}

//新增采购申请
export function insertRequirement(data) {
  return request({
    url: '/srm/purchaseRequirement/insertRequirement',
    method: 'post',
    data: data
  })
}

//修改采购申请
export function updateRequirement(data) {
  return request({
    url: '/srm/purchaseRequirement/updateRequirement',
    method: 'put',
    data: data
  })
}

//删除采购申请（物理删除）
export function deleteRequirementByIds(requirementIds) {
  return request({
    url: '/srm/purchaseRequirement/deleteRequirementByIds/' + requirementIds,
    method: 'delete'
  })
}

//提交审批
export function submitRequirement(requirementId) {
  return request({
    url: '/srm/purchaseRequirement/submitRequirement/' + requirementId,
    method: 'put'
  })
}

//审批采购申请（1 通过 / 2 驳回）
export function auditRequirement(data) {
  return request({
    url: '/srm/purchaseRequirement/auditRequirement',
    method: 'put',
    data: data
  })
}
