import { ref } from 'vue'

function normalizeError(error) {
  return error instanceof Error ? error : new Error(String(error ?? '请求失败'))
}

export function useRequestState() {
  const loading = ref(false)
  const error = ref(null)
  const succeeded = ref(false)
  let generation = 0

  async function execute(loader) {
    const currentGeneration = ++generation
    loading.value = true
    error.value = null
    succeeded.value = false

    try {
      const data = await loader()
      if (currentGeneration !== generation) {
        return { ok: false, stale: true }
      }
      succeeded.value = true
      return { ok: true, data }
    } catch (reason) {
      const requestError = normalizeError(reason)
      if (currentGeneration !== generation) {
        return { ok: false, stale: true }
      }
      error.value = requestError
      return { ok: false, error: requestError }
    } finally {
      if (currentGeneration === generation) {
        loading.value = false
      }
    }
  }

  return { loading, error, succeeded, execute }
}
