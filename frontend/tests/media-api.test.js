import { afterEach, test } from 'node:test'
import assert from 'node:assert/strict'
import http from '../src/api/http.js'
import {
  addFreehand,
  addFreehandCategory,
  addImage,
  addImageCategory,
  deleteFreehand,
  deleteFreehandCategory,
  deleteImage,
  deleteImageCategory,
  fetchAllFreehandCategories,
  fetchAllImageCategories,
  fetchFreehand,
  fetchFreehandCategories,
  fetchFreehands,
  fetchImage,
  fetchImageCategories,
  fetchImages,
  updateFreehand,
  updateFreehandCategory,
  updateImage,
  updateImageCategory,
  validateCategory,
  validateImageFile
} from '../src/api/media.js'

const originalAdapter = http.defaults.adapter

afterEach(() => {
  http.defaults.adapter = originalAdapter
})

function mockApi(data = null) {
  const calls = []
  http.defaults.adapter = async (config) => {
    calls.push(config)
    return {
      data: { code: 200, message: 'ok', data },
      status: 200,
      statusText: 'OK',
      headers: {},
      config
    }
  }
  return calls
}

test('图片接口使用文档规定的路径、参数和类别请求体', async () => {
  const calls = mockApi({ list: [], total: 0, pageNum: 2, pageSize: 12 })

  await fetchImages({ categoryId: 5, pageNum: 2, pageSize: 12 })
  await fetchImage(7)
  await updateImage(7, ' landscape ')
  await deleteImage(7)

  assert.equal(calls[0].url, '/image/list')
  assert.deepEqual(calls[0].params, { categoryId: 5, pageNum: 2, pageSize: 12 })
  assert.equal(calls[1].url, '/image/7')
  assert.equal(calls[1].method, 'get')
  assert.equal(calls[2].url, '/image/update/7')
  assert.equal(calls[2].method, 'post')
  assert.deepEqual(JSON.parse(calls[2].data), { category: 'landscape' })
  assert.equal(calls[3].url, '/image/delete/7')
  assert.equal(calls[3].method, 'post')
})

test('手绘图接口使用独立路径并保留上传者详情数据结构', async () => {
  const detail = { id: 9, uploader: { id: 2, nickname: '栗子' } }
  const calls = mockApi(detail)

  await fetchFreehands({ categoryId: 9, pageNum: 1, pageSize: 10 })
  const result = await fetchFreehand(9)
  await updateFreehand(9, 'color')
  await deleteFreehand(9)

  assert.equal(result, detail)
  assert.equal(calls[0].url, '/freehand/list')
  assert.deepEqual(calls[0].params, { categoryId: 9, pageNum: 1, pageSize: 10 })
  assert.equal(calls[1].url, '/freehand/9')
  assert.equal(calls[2].url, '/freehand/update/9')
  assert.deepEqual(JSON.parse(calls[2].data), { category: 'color' })
  assert.equal(calls[3].url, '/freehand/delete/9')
})

test('类别接口分别读取与维护全站图片和手绘图分类', async () => {
  const calls = mockApi([{ id: 1, name: 'portrait' }])

  await fetchImageCategories()
  await fetchFreehandCategories()
  await fetchAllImageCategories()
  await fetchAllFreehandCategories()
  await addImageCategory(' portrait ')
  await updateImageCategory(3, ' landscape ')
  await deleteImageCategory(3)
  await addFreehandCategory(' sketch ')
  await updateFreehandCategory(4, ' color ')
  await deleteFreehandCategory(4)

  assert.equal(calls[0].url, '/image/categories')
  assert.equal(calls[0].method, 'get')
  assert.equal(calls[1].url, '/freehand/categories')
  assert.equal(calls[1].method, 'get')
  assert.equal(calls[2].url, '/image/categories/all')
  assert.equal(calls[3].url, '/freehand/categories/all')
  assert.equal(calls[4].url, '/image/categories/add')
  assert.deepEqual(JSON.parse(calls[4].data), { name: 'portrait' })
  assert.equal(calls[5].url, '/image/categories/update/3')
  assert.deepEqual(JSON.parse(calls[5].data), { name: 'landscape' })
  assert.equal(calls[6].url, '/image/categories/delete/3')
  assert.equal(calls[7].url, '/freehand/categories/add')
  assert.deepEqual(JSON.parse(calls[7].data), { name: 'sketch' })
  assert.equal(calls[8].url, '/freehand/categories/update/4')
  assert.deepEqual(JSON.parse(calls[8].data), { name: 'color' })
  assert.equal(calls[9].url, '/freehand/categories/delete/4')
})

test('上传接口提交 file 和清理后的 category 表单字段', async () => {
  const calls = mockApi({ id: 1 })
  const file = new File(['image'], 'draft.png', { type: 'image/png' })

  await addImage(file, ' portrait ')
  await addFreehand(file, ' sketch ')

  for (const [index, path] of ['/image/add', '/freehand/add'].entries()) {
    assert.equal(calls[index].url, path)
    assert.equal(calls[index].method, 'post')
    assert.equal(calls[index].data.get('category'), index === 0 ? 'portrait' : 'sketch')
    assert.equal(calls[index].data.get('file'), file)
  }
})

test('类别校验覆盖空白、长度和非法路径字符', () => {
  assert.equal(validateCategory(' sketch '), 'sketch')
  assert.throws(() => validateCategory('   '), /类别不能为空/)
  assert.throws(() => validateCategory('a'.repeat(51)), /不能超过50/)
  assert.throws(() => validateCategory('a/b'), /不能包含/)
  assert.throws(() => validateCategory('a\\b'), /不能包含/)
  assert.throws(() => validateCategory('a..b'), /不能包含/)
  assert.throws(() => validateCategory('a?b'), /不能包含/)
  assert.throws(() => validateCategory('a#b'), /不能包含/)
})

test('图片校验拒绝不支持的格式和超过 10MB 的文件', () => {
  assert.doesNotThrow(() => validateImageFile({ type: 'image/webp', size: 10 * 1024 * 1024 }))
  assert.throws(() => validateImageFile({ type: 'image/gif', size: 100 }), /只支持/)
  assert.throws(() => validateImageFile({ type: 'image/png', size: 10 * 1024 * 1024 + 1 }), /10MB/)
})
