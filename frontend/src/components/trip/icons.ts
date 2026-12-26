const ICONS: Record<string, string> = {
  TRAVEL: '🧳',
  FLIGHT: '✈️',
  TRAIN: '🚆',
  CAB: '🚕',
  STAY: '🏨',
  HOTEL: '🏨',
  VISIT: '📍',
  MEAL: '🍽️',
  RESTAURANT: '🍽️',
}

export function iconFor(type: string): string {
  return ICONS[type] ?? '•'
}
