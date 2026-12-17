import request from './request'

export const loginApi = (data) => request.post('/auth/login', data)
export const registerApi = (data) => request.post('/auth/register', data)
export const getMeApi = () => request.get('/users/me')
export const updateMeApi = (data) => request.put('/users/me', data)

// 线索评论
export const getCommentsApi = (itemId) => request.get(`/comments/item/${itemId}`)
export const postCommentApi = (data) => request.post('/comments', data)
export const deleteCommentApi = (id) => request.delete(`/comments/${id}`)

// 站内消息通知
export const getNotificationsApi = () => request.get('/notifications')
export const markNotifyReadApi = (id) => request.put(`/notifications/${id}/read`)
export const markAllNotifyReadApi = () => request.put('/notifications/read-all')
