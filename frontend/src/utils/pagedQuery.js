export function createPagedQuery(filters, load) {
  const run = () => load({ ...filters })

  return {
    search() {
      filters.current = 1
      return run()
    },
    page(current = filters.current) {
      filters.current = current
      return run()
    },
    size(size = filters.size) {
      filters.size = size
      filters.current = 1
      return run()
    },
  }
}
