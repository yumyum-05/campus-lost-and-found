import request from './request'

// 智能撮合
export const getMatchesApi = (scope = 'all') => request.get('/matches/mine', { params: { scope } })
export const scanMatchesApi = () => request.post('/matches/scan')
export const dismissMatchApi = (id) => request.patch(`/matches/${id}/dismiss`)

// 举报与管理员审核
export const submitReportApi = (data) => request.post('/reports', data)
export const getAuditQueueApi = (status = 'PENDING') => request.get('/admin/audits', { params: { status } })
export const handleAuditApi = (id, data) => request.post(`/admin/audits/${id}/handle`, data)
export const getAdminUsersApi = () => request.get('/admin/users')
export const toggleUserStatusApi = (userId, status) => request.patch(`/admin/users/${userId}/status`, { status })
export const updateAdminUserApi = (userId, data) => request.put(`/admin/users/${userId}`, data)

// 统计与报表
export const getStatsOverviewApi = () => request.get('/stats/overview')
export const getStatsTrendApi = () => request.get('/stats/trend')
