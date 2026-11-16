import http from './http.js'
import { validateImageFile } from './media'

/**
 * 当前活动，没有活动时返回 null
 */
export function fetchCurrentActivity() {
  return http.get('/activity/current')
}

/**
 * 往期活动列表
 */
export function fetchActivityHistory() {
  return http.get('/activity/list')
}

export function fetchActivity(id) {
  return http.get(`/activity/${id}`)
}

/**
 * 活动参赛作品，sort 支持 votes / latest
 */
export function fetchActivitySubmissions(id, params = {}) {
  return http.get(`/activity/${id}/submissions`, { params })
}

/**
 * 活动投稿：一张手绘图，类别由活动统一指定
 */
export function submitActivityWork(id, file) {
  validateImageFile(file)
  const form = new FormData()
  form.append('file', file)
  return http.post(`/activity/${id}/submit`, form)
}

/**
 * 投票 / 取消 / 改投，全活动每人一票
 */
export function voteActivityWork(id, submissionId) {
  return http.post(`/activity/${id}/vote`, { submissionId })
}
