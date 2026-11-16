/**
 * RustFS 漫画资源采用三级前缀存储：
 *   bucket: comic
 *   objectKey: {comicId}/{epNo}/{page}.{ext}
 * 例：comicID=3、第 1 话、第 1 页
 *   http://8.148.82.230:9000/comic/3/1/1.webp
 *
 * 后端只返回本话总页数 totalPage，具体每一页 URL 由前端按序拼接。
 */
const BASE = (import.meta.env.VITE_RUFS_BASE_URL || 'http://8.148.82.230:9000').replace(/\/+$/, '')
const BUCKET = import.meta.env.VITE_COMIC_BUCKET || 'comic'
const EXT = (import.meta.env.VITE_PAGE_EXT || 'webp').replace(/^\./, '')

export const RUFS_BASE = BASE

export function pageUrl(comicId, epNo, page) {
  return `${BASE}/${BUCKET}/${comicId}/${epNo}/${page}.${EXT}`
}

export function buildPageUrls(comicId, epNo, totalPage) {
  const count = Number(totalPage) || 0
  return Array.from({ length: count }, (_, index) => ({
    page: index + 1,
    src: pageUrl(comicId, epNo, index + 1)
  }))
}

export function chapterLabel(epNo) {
  return `第${epNo}话`
}
