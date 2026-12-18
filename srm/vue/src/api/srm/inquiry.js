import request from '@/utils/request'

//查询询价单列表
export function selectInquiryList(query) {
  return request({
    url: '/srm/inquiry/selectInquiryList',
    method: 'get',
    params: query
  })
}

//根据ID查询询价单详情（含明细）
export function selectInquiryById(inquiryId) {
  return request({
    url: '/srm/inquiry/selectInquiryById/' + inquiryId,
    method: 'get'
  })
}

//新增询价单
export function insertInquiry(data) {
  return request({
    url: '/srm/inquiry/insertInquiry',
    method: 'post',
    data: data
  })
}

//修改询价单
export function updateInquiry(data) {
  return request({
    url: '/srm/inquiry/updateInquiry',
    method: 'put',
    data: data
  })
}

//删除询价单（物理删除）
export function deleteInquiryByIds(inquiryIds) {
  return request({
    url: '/srm/inquiry/deleteInquiryByIds/' + inquiryIds,
    method: 'delete'
  })
}

//查询询价单的受邀供应商列表
export function selectInquirySupplierList(inquiryId) {
  return request({
    url: '/srm/inquiry/selectInquirySupplierList/' + inquiryId,
    method: 'get'
  })
}

//邀请供应商整单保存
export function saveInquirySuppliers(data) {
  return request({
    url: '/srm/inquiry/saveInquirySuppliers',
    method: 'post',
    data: data
  })
}

//发布询价单（草稿 → 报价中）
export function publishInquiry(inquiryId) {
  return request({
    url: '/srm/inquiry/publishInquiry/' + inquiryId,
    method: 'put'
  })
}

//截止报价（报价中 → 已截止）
export function closeQuote(inquiryId) {
  return request({
    url: '/srm/inquiry/closeQuote/' + inquiryId,
    method: 'put'
  })
}

//流标（已截止 → 已流标）
export function failInquiry(data) {
  return request({
    url: '/srm/inquiry/failInquiry',
    method: 'put',
    data: data
  })
}

//关闭询价单（草稿/报价中 → 已关闭）
export function cancelInquiry(data) {
  return request({
    url: '/srm/inquiry/cancelInquiry',
    method: 'put',
    data: data
  })
}

//定标（已截止 → 已定标，整单选定一家中标供应商）
export function awardInquiry(data) {
  return request({
    url: '/srm/inquiry/awardInquiry',
    method: 'put',
    data: data
  })
}

//采购申请转询价（生成询价草稿并回写已转数量）
export function convertInquiry(data) {
  return request({
    url: '/srm/inquiry/convertInquiry',
    method: 'post',
    data: data
  })
}
