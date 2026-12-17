import request from './request'

export const listItemsApi = (params) => request.get('/items', { params })
export const getMyItemsApi = () => request.get('/items/mine')
export const getItemDetailApi = (id) => request.get(`/items/${id}`)
export const publishItemApi = (data) => request.post('/items', data)
export const updateItemApi = (id, data) => request.put(`/items/${id}`, data)
export const resolveItemApi = (id) => request.patch(`/items/${id}/resolve`)
export const deleteItemApi = (id) => request.delete(`/items/${id}`)
export const getMapStatsApi = () => request.get('/items/map-stats')

// 防冒领认领核验
export const submitClaimApi = (data) => request.post('/claims', data)
export const getMyClaimsApi = () => request.get('/claims/mine')
export const getReceivedClaimsApi = () => request.get('/claims/received')
export const reviewClaimApi = (claimId, data) => request.post(`/claims/${claimId}/review`, data)

// 图片上传
export const uploadFileApi = (file) => {
  const fd = new FormData()
  fd.append('file', file)
  return request.post('/files/upload', fd, { headers: { 'Content-Type': 'multipart/form-data' } })
}
