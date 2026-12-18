import request from '@/utils/request'

//查询询价单下的报价列表（含明细）
export function selectQuotationList(inquiryId) {
  return request({
    url: '/srm/quotation/selectQuotationList/' + inquiryId,
    method: 'get'
  })
}

//保存报价（新增或覆盖，仅报价中且未截止）
export function saveQuotation(data) {
  return request({
    url: '/srm/quotation/saveQuotation',
    method: 'post',
    data: data
  })
}

//询价比价（物料横向对比 + 最低价/最快交期标识 + 综合得分排名）
export function selectComparison(inquiryId) {
  return request({
    url: '/srm/quotation/selectComparison/' + inquiryId,
    method: 'get'
  })
}
