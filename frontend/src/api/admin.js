import http from './http'
import { validateCategory } from './media'

export function listUsers(params) {
  return http.get('/admin/user/list', { params })
}

export function getUser(id) {
  return http.get(`/admin/user/${id}`)
}

export function updateUser(id, payload) {
  return http.post(`/admin/user/update/${id}`, payload)
}

export function deleteUser(id) {
  return http.post(`/admin/user/delete/${id}`)
}

export function updateImageAsAdmin(id, category) {
  return http.post(`/admin/image/update/${id}`, { category: validateCategory(category) })
}

export function deleteImageAsAdmin(id) {
  return http.post(`/admin/image/delete/${id}`)
}

export function updateFreehandAsAdmin(id, category) {
  return http.post(`/admin/freehand/update/${id}`, { category: validateCategory(category) })
}

export function deleteFreehandAsAdmin(id) {
  return http.post(`/admin/freehand/delete/${id}`)
}

export function listActivities() {
  return http.get('/admin/activity/list')
}

export function addActivity(payload) {
  return http.post('/admin/activity/add', payload)
}

export function updateActivity(id, payload) {
  return http.post(`/admin/activity/update/${id}`, payload)
}

export function uploadActivityCover(file) {
  const form = new FormData()
  form.append('file', file)
  return http.post('/admin/activity/cover', form)
}
