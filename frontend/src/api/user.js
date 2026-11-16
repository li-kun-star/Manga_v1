import http from './http.js'

export function sendCode(email) {
  return http.post('/email/send', { email })
}

export function register(payload) {
  return http.post('/user/register', payload)
}

export function login(payload) {
  return http.post('/user/login', payload, { skipAuthRedirect: true })
}

export function logout() {
  return http.post('/user/logout', null, { skipAuthRedirect: true })
}

export function fetchMe() {
  return http.get('/user/me', { skipAuthRedirect: true })
}

export function updateMe(payload) {
  return http.post('/user/update/me', payload)
}

export function uploadAvatar(file) {
  const form = new FormData()
  form.append('file', file)
  return http.post('/user/avatar', form)
}

export function preUploadAvatar(file) {
  const form = new FormData()
  form.append('file', file)
  return http.post('/user/avatar/pre-upload', form)
}
