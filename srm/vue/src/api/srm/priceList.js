import request from '@/utils/request'

//查询价目列表
export function selectPriceListList(query) {
  return request({
    url: '/srm/priceList/selectPriceListList',
    method: 'get',
    params: query
  })
}

//根据价目ID查询详情
export function selectPriceListById(priceId) {
  return request({
    url: '/srm/priceList/selectPriceListById/' + priceId,
    method: 'get'
  })
}

//新增价目
export function insertPriceList(data) {
  return request({
    url: '/srm/priceList/insertPriceList',
    method: 'post',
    data: data
  })
}

//修改价目
export function updatePriceList(data) {
  return request({
    url: '/srm/priceList/updatePriceList',
    method: 'put',
    data: data
  })
}

//删除价目（物理删除）
export function deletePriceListByIds(priceIds) {
  return request({
    url: '/srm/priceList/deletePriceListByIds/' + priceIds,
    method: 'delete'
  })
}
