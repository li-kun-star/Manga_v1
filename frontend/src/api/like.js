import http from './http.js'

/**
 * 切换当前用户对图片 / 手绘图的点赞状态
 *
 * @param {string} targetType image 或 freehand
 * @param {number} targetId 内容 ID
 * @returns {Promise<{ liked: boolean, likeCount: number }>}
 */
export function toggleLike(targetType, targetId) {
  return http.post('/like/toggle', { targetType, targetId })
}
