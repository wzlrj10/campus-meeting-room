import assert from 'node:assert/strict'
import test from 'node:test'

import { createPagedQuery } from '../src/utils/pagedQuery.js'

test('search resets current before loading a filter snapshot', async () => {
  const filters = { keyword: 'design', current: 4, size: 10 }
  let loadedFilters
  const { search } = createPagedQuery(filters, async (snapshot) => {
    loadedFilters = snapshot
    assert.equal(filters.current, 1)
  })

  await search()

  assert.deepEqual(loadedFilters, { keyword: 'design', current: 1, size: 10 })
  assert.notEqual(loadedFilters, filters)
})

test('page preserves the selected current page and loads a snapshot', async () => {
  const filters = { keyword: '', current: 3, size: 10 }
  let loadedFilters
  const { page } = createPagedQuery(filters, async (snapshot) => {
    loadedFilters = snapshot
  })

  await page()

  assert.equal(filters.current, 3)
  assert.deepEqual(loadedFilters, { keyword: '', current: 3, size: 10 })
  assert.notEqual(loadedFilters, filters)
})

test('size resets current before loading a filter snapshot', async () => {
  const filters = { keyword: '', current: 5, size: 20 }
  let loadedFilters
  const { size } = createPagedQuery(filters, async (snapshot) => {
    loadedFilters = snapshot
    assert.equal(filters.current, 1)
  })

  await size()

  assert.deepEqual(loadedFilters, { keyword: '', current: 1, size: 20 })
  assert.notEqual(loadedFilters, filters)
})
