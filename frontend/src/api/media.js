import http from './http.js'

const MAX_FILE_SIZE = 10 * 1024 * 1024
const IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/webp']

export function validateCategory(value) {
  const category = String(value || '').trim()
  if (!category) throw new Error('类别不能为空')
  if (category.length > 50) throw new Error('类别长度不能超过50个字符')
  if (['/', '\\', '..', '?', '#'].some((char) => category.includes(char))) {
    throw new Error('类别不能包含 /、\\、..、? 或 #')
  }
  return category
}

export function validateImageFile(file) {
  if (!file) throw new Error('请选择图片')
  if (!IMAGE_TYPES.includes(file.type)) throw new Error('只支持 jpg / jpeg / png / webp 图片')
  if (file.size > MAX_FILE_SIZE) throw new Error('图片大小不能超过 10MB')
}

function upload(path, file, category) {
  validateImageFile(file)
  const form = new FormData()
  form.append('file', file)
  form.append('category', validateCategory(category))
  return http.post(path, form)
}

export function fetchImages(params = {}) {
  return http.get('/image/list', { params })
}

export function fetchImage(id) {
  return http.get(`/image/${id}`)
}

export function fetchImageCategories() {
  return http.get('/image/categories')
}

export function fetchAllImageCategories() {
  return http.get('/image/categories/all')
}

export function addImageCategory(name) {
  return http.post('/image/categories/add', { name: validateCategory(name) })
}

export function updateImageCategory(id, name) {
  return http.post(`/image/categories/update/${id}`, { name: validateCategory(name) })
}

export function deleteImageCategory(id) {
  return http.post(`/image/categories/delete/${id}`)
}

export function addImage(file, category) {
  return upload('/image/add', file, category)
}

export function updateImage(id, category) {
  return http.post(`/image/update/${id}`, { category: validateCategory(category) })
}

export function deleteImage(id) {
  return http.post(`/image/delete/${id}`)
}

export function fetchFreehands(params = {}) {
  return http.get('/freehand/list', { params })
}

export function fetchFreehand(id) {
  return http.get(`/freehand/${id}`)
}

export function fetchFreehandCategories() {
  return http.get('/freehand/categories')
}

export function fetchAllFreehandCategories() {
  return http.get('/freehand/categories/all')
}

export function addFreehandCategory(name) {
  return http.post('/freehand/categories/add', { name: validateCategory(name) })
}

export function updateFreehandCategory(id, name) {
  return http.post(`/freehand/categories/update/${id}`, { name: validateCategory(name) })
}

export function deleteFreehandCategory(id) {
  return http.post(`/freehand/categories/delete/${id}`)
}

export function addFreehand(file, category) {
  return upload('/freehand/add', file, category)
}

export function updateFreehand(id, category) {
  return http.post(`/freehand/update/${id}`, { category: validateCategory(category) })
}

export function deleteFreehand(id) {
  return http.post(`/freehand/delete/${id}`)
}
