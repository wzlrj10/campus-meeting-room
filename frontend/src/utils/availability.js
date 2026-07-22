import { reactive } from 'vue'

function normalizeError(error) {
  return error instanceof Error ? error : new Error(String(error ?? '空闲时段加载失败'))
}

export function createAvailabilityLoader(fetchAvailability) {
  const states = reactive({})
  const roomVersions = new Map()
  let generation = 0

  const roomIdOf = (room) => typeof room === 'object' ? room.id : room

  function nextRoomVersion(roomId) {
    const version = (roomVersions.get(roomId) ?? 0) + 1
    roomVersions.set(roomId, version)
    return version
  }

  function canCommit(roomId, requestGeneration, requestVersion) {
    return requestGeneration === generation
      && requestVersion === roomVersions.get(roomId)
  }

  async function fetchRoom(room, date, requestGeneration, requestVersion) {
    const roomId = roomIdOf(room)
    try {
      const data = await fetchAvailability(roomId, date)
      if (canCommit(roomId, requestGeneration, requestVersion)) {
        states[roomId] = { loading: false, error: null, data, date }
      }
    } catch (reason) {
      if (canCommit(roomId, requestGeneration, requestVersion)) {
        states[roomId] = {
          loading: false,
          error: normalizeError(reason),
          data: null,
          date,
        }
      }
    }
  }

  async function load(rooms, date) {
    const requestGeneration = ++generation
    const requests = rooms.map((room) => {
      const roomId = roomIdOf(room)
      const requestVersion = nextRoomVersion(roomId)
      states[roomId] = { loading: true, error: null, data: null, date }
      return fetchRoom(room, date, requestGeneration, requestVersion)
    })
    await Promise.all(requests)
    return states
  }

  async function retry(room, date) {
    const roomId = roomIdOf(room)
    const requestGeneration = generation
    const requestVersion = nextRoomVersion(roomId)
    states[roomId] = { loading: true, error: null, data: null, date }
    await fetchRoom(room, date, requestGeneration, requestVersion)
    return states[roomId]
  }

  return { states, load, retry }
}
