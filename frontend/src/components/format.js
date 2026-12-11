export function dateLabel(value, withTime = false) {
  return value ? new Intl.DateTimeFormat('en', {
    month: 'short',
    day: 'numeric',
    year: 'numeric',
    ...(withTime ? {
      hour: 'numeric',
      minute: '2-digit'
    } : {})
  }).format(new Date(value)) : '—';
}
export function displayName(name) {
  return name?.replaceAll('_', ' ') || 'Team member';
}
export function initials(name) {
  return displayName(name).split(' ').map(part => part[0]).slice(0, 2).join('').toUpperCase();
}
