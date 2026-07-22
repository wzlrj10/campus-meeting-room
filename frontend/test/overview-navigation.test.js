import test from 'node:test'
import assert from 'node:assert/strict'

import { getOverviewBookingsRoute } from '../src/utils/overviewNavigation.js'

const bookingDate = '2026-07-18'

test('students open their personal bookings', () => {
  assert.deepEqual(getOverviewBookingsRoute('STUDENT', bookingDate), {
    name: 'bookings',
  })
})

test('unknown roles fall back to personal bookings', () => {
  assert.deepEqual(getOverviewBookingsRoute('UNKNOWN_ROLE', bookingDate), {
    name: 'bookings',
  })
})

test('teachers open reports filtered to the selected date', () => {
  assert.deepEqual(getOverviewBookingsRoute('TEACHER', bookingDate), {
    name: 'reports',
    query: { bookingDate },
  })
})

test('system administrators open reports filtered to the selected date', () => {
  assert.deepEqual(getOverviewBookingsRoute('SYS_ADMIN', bookingDate), {
    name: 'reports',
    query: { bookingDate },
  })
})
