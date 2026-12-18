import request from '@/utils/request'

//查询收货单列表
export function selectReceiptList(query) {
  return request({
    url: '/srm/receipt/selectReceiptList',
    method: 'get',
    params: query
  })
}

//根据ID查询收货单详情（含明细）
export function selectReceiptById(receiptId) {
  return request({
    url: '/srm/receipt/selectReceiptById/' + receiptId,
    method: 'get'
  })
}

//查询可收货订单列表（已审批未完结且存在未收齐明细）
export function selectReceivableOrderList() {
  return request({
    url: '/srm/receipt/selectReceivableOrderList',
    method: 'get'
  })
}

//查询收货来源订单（订单头与明细，附可收数量）
export function selectReceiptSourceOrder(orderId) {
  return request({
    url: '/srm/receipt/selectReceiptSourceOrder/' + orderId,
    method: 'get'
  })
}

//新增收货单（保存即生效，回写订单累计收货与状态）
export function insertReceipt(data) {
  return request({
    url: '/srm/receipt/insertReceipt',
    method: 'post',
    data: data
  })
}
