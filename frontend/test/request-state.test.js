import assert from 'node:assert/strict'
import test from 'node:test'

import { useRequestState } from '../src/composables/useRequestState.js'

test('execute distinguishes a rejected request from a successful empty result', async () => {
  const successfulState = useRequestState()
  const success = await successfulState.execute(async () => [])

  assert.deepEqual(success, { ok: true, data: [] })
  assert.equal(successfulState.loading.value, false)
  assert.equal(successfulState.error.value, null)
  assert.equal(successfulState.succeeded.value, true)

  const rejectedState = useRequestState()
  const requestError = new Error('request failed')
  const failure = await rejectedState.execute(async () => {
    throw requestError
  })

  assert.deepEqual(failure, { ok: false, error: requestError })
  assert.equal(rejectedState.loading.value, false)
  assert.equal(rejectedState.error.value, requestError)
  assert.equal(rejectedState.succeeded.value, false)
})

test('execute clears prior error and success state when a new request starts', async () => {
  const state = useRequestState()
  const priorError = new Error('first request failed')

  await state.execute(async () => {
    throw priorError
  })
  assert.equal(state.error.value, priorError)

  let resolveRecovery
  const recovery = state.execute(
    () => new Promise((resolve) => {
      resolveRecovery = resolve
    })
  )

  assert.equal(state.loading.value, true)
  assert.equal(state.error.value, null)
  assert.equal(state.succeeded.value, false)

  resolveRecovery([])
  await recovery
  assert.equal(state.succeeded.value, true)

  let resolveRefresh
  const refresh = state.execute(
    () => new Promise((resolve) => {
      resolveRefresh = resolve
    })
  )

  assert.equal(state.loading.value, true)
  assert.equal(state.error.value, null)
  assert.equal(state.succeeded.value, false)

  resolveRefresh(['fresh'])
  await refresh
})

test('an older successful request is reported as stale after a newer request starts', async () => {
  const state = useRequestState()
  let resolveOlder
  let resolveNewer

  const older = state.execute(() => new Promise((resolve) => {
    resolveOlder = resolve
  }))
  const newer = state.execute(() => new Promise((resolve) => {
    resolveNewer = resolve
  }))

  resolveNewer(['newer'])
  assert.deepEqual(await newer, { ok: true, data: ['newer'] })

  resolveOlder(['older'])
  assert.deepEqual(await older, { ok: false, stale: true })
  assert.equal(state.succeeded.value, true)
  assert.equal(state.error.value, null)
})
