import request from '@/utils/request'

//查询订单列表
export function selectOrderList(query) {
  return request({
    url: '/srm/order/selectOrderList',
    method: 'get',
    params: query
  })
}

//根据ID查询订单详情（含明细）
export function selectOrderById(purchaseOrderId) {
  return request({
    url: '/srm/order/selectOrderById/' + purchaseOrderId,
    method: 'get'
  })
}

//新增订单（主表与明细一次保存）
export function insertOrder(data) {
  return request({
    url: '/srm/order/insertOrder',
    method: 'post',
    data: data
  })
}

//修改订单（仅草稿）
export function updateOrder(data) {
  return request({
    url: '/srm/order/updateOrder',
    method: 'put',
    data: data
  })
}

//删除订单（物理删除）
export function deleteOrderByIds(purchaseOrderIds) {
  return request({
    url: '/srm/order/deleteOrderByIds/' + purchaseOrderIds,
    method: 'delete'
  })
}

//由定标结果生成订单草稿
export function convertOrder(data) {
  return request({
    url: '/srm/order/convertOrder',
    method: 'post',
    data: data
  })
}

//提交订单审批（草稿 -> 待审批）
export function submitOrder(purchaseOrderId) {
  return request({
    url: '/srm/order/submitOrder/' + purchaseOrderId,
    method: 'put'
  })
}

//审批订单（仅超级管理员）
export function auditOrder(data) {
  return request({
    url: '/srm/order/auditOrder',
    method: 'put',
    data: data
  })
}

//取消订单（草稿/待审批 -> 已取消）
export function cancelOrder(data) {
  return request({
    url: '/srm/order/cancelOrder',
    method: 'put',
    data: data
  })
}

//关闭订单剩余数量（待发货/部分到货 -> 已关闭）
export function closeOrder(data) {
  return request({
    url: '/srm/order/closeOrder',
    method: 'put',
    data: data
  })
}
