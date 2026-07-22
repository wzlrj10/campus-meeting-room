export function getOverviewBookingsRoute(roleCode, bookingDate) {
  if (roleCode === 'TEACHER' || roleCode === 'SYS_ADMIN') {
    return {
      name: 'reports',
      query: { bookingDate },
    }
  }
  return { name: 'bookings' }
}
