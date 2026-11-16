import http from './http'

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
