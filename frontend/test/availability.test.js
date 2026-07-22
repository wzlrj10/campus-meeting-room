import test from 'node:test'
import assert from 'node:assert/strict'

import { createAvailabilityLoader } from '../src/utils/availability.js'

function deferred() {
  let resolve
  let reject
  const promise = new Promise((resolvePromise, rejectPromise) => {
    resolve = resolvePromise
    reject = rejectPromise
  })

  return { promise, resolve, reject }
}

test('load synchronously marks every room as loading', async () => {
  const rooms = [{ id: 11 }, { id: 22 }]
  const requests = new Map(rooms.map((room) => [room.id, deferred()]))
  const calls = []
  const loader = createAvailabilityLoader((roomId, date) => {
    calls.push([roomId, date])
    return requests.get(roomId).promise
  })

  const loading = loader.load(rooms, '2026-07-18')

  assert.deepEqual(loader.states[11], {
    loading: true,
    error: null,
    data: null,
    date: '2026-07-18',
  })
  assert.deepEqual(loader.states[22], {
    loading: true,
    error: null,
    data: null,
    date: '2026-07-18',
  })
  assert.deepEqual(calls, [
    [11, '2026-07-18'],
    [22, '2026-07-18'],
  ])

  requests.get(11).resolve(['11:00-12:00'])
  requests.get(22).resolve(['14:00-15:00'])
  await loading
})

test('an older load generation cannot overwrite a newer date', async () => {
  const requests = new Map()
  const loader = createAvailabilityLoader((roomId, date) => {
    const request = deferred()
    requests.set(`${roomId}:${date}`, request)
    return request.promise
  })
  const rooms = [{ id: 7 }]

  const olderLoad = loader.load(rooms, '2026-07-18')
  const newerLoad = loader.load(rooms, '2026-07-19')

  requests.get('7:2026-07-19').resolve(['new-date-result'])
  await newerLoad
  assert.deepEqual(loader.states[7], {
    loading: false,
    error: null,
    data: ['new-date-result'],
    date: '2026-07-19',
  })

  requests.get('7:2026-07-18').resolve(['stale-result'])
  await olderLoad
  assert.deepEqual(loader.states[7], {
    loading: false,
    error: null,
    data: ['new-date-result'],
    date: '2026-07-19',
  })
})

test('one room rejection does not discard another room success', async () => {
  const requests = new Map([
    [1, deferred()],
    [2, deferred()],
  ])
  const loader = createAvailabilityLoader((roomId) => requests.get(roomId).promise)
  const failure = new Error('room 2 unavailable')

  const loading = loader.load([{ id: 1 }, { id: 2 }], '2026-07-20')
  requests.get(1).resolve(['08:00-09:00'])
  requests.get(2).reject(failure)
  await loading

  assert.deepEqual(loader.states[1], {
    loading: false,
    error: null,
    data: ['08:00-09:00'],
    date: '2026-07-20',
  })
  assert.equal(loader.states[2].loading, false)
  assert.equal(loader.states[2].error, failure)
  assert.equal(loader.states[2].data, null)
  assert.equal(loader.states[2].date, '2026-07-20')
})

test('retry updates only its room and preserves other in-flight requests', async () => {
  const initialRoom1 = deferred()
  const retriedRoom1 = deferred()
  const initialRoom2 = deferred()
  let room1Calls = 0
  const loader = createAvailabilityLoader((roomId) => {
    if (roomId === 2) return initialRoom2.promise
    room1Calls += 1
    return room1Calls === 1 ? initialRoom1.promise : retriedRoom1.promise
  })
  const rooms = [{ id: 1 }, { id: 2 }]

  const initialLoad = loader.load(rooms, '2026-07-21')
  const retry = loader.retry(rooms[0], '2026-07-21')

  assert.deepEqual(loader.states[2], {
    loading: true,
    error: null,
    data: null,
    date: '2026-07-21',
  })

  retriedRoom1.resolve(['retry-result'])
  await retry
  initialRoom1.resolve(['stale-initial-result'])
  initialRoom2.resolve(['room-2-result'])
  await initialLoad

  assert.deepEqual(loader.states[1], {
    loading: false,
    error: null,
    data: ['retry-result'],
    date: '2026-07-21',
  })
  assert.deepEqual(loader.states[2], {
    loading: false,
    error: null,
    data: ['room-2-result'],
    date: '2026-07-21',
  })
})
