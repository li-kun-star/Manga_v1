import http from './http'

export function fetchComics(params = {}) {
  return http.get('/comic/list', { params })
}

export function fetchComic(id) {
  return http.get(`/comic/${id}`)
}

export function fetchEpisodes(comicId) {
  return http.get('/comic/Episode', { params: { comicID: comicId } })
}

export function addComic(payload) {
  return http.post('/comic/add', payload)
}

export function uploadCover(file) {
  const form = new FormData()
  form.append('file', file)
  return http.post('/comic/uploadCover', form)
}
