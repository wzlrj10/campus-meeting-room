import assert from 'node:assert/strict'
import test from 'node:test'

import { getShanghaiDateString, isBeforeShanghaiToday } from '../src/utils/date.js'

test('Shanghai date follows Asia Shanghai across the UTC day boundary', () => {
  assert.equal(
    getShanghaiDateString(new Date('2026-07-17T16:30:00.000Z')),
    '2026-07-18'
  )
})

test('past picker dates are compared with the Shanghai calendar date', () => {
  const now = new Date('2026-07-17T16:30:00.000Z')

  assert.equal(isBeforeShanghaiToday(new Date(2026, 6, 17), now), true)
  assert.equal(isBeforeShanghaiToday(new Date(2026, 6, 18), now), false)
  assert.equal(isBeforeShanghaiToday(new Date(2026, 6, 19), now), false)
})
