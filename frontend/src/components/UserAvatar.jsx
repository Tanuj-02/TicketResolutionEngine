const ROLE_STYLES = {
  ADMIN: 'bg-amber-100 text-amber-800 ring-amber-300',
  AGENT: 'bg-indigo-100 text-indigo-800 ring-indigo-300',
  USER: 'bg-sky-100 text-sky-800 ring-sky-300',
  DELETED: 'bg-slate-200 text-slate-500 ring-slate-300',
};

export function UserAvatar({ username, role, size = 'md', deleted = false }) {
  const initials = deleted
    ? '?'
    : (username || 'U')
        .trim()
        .split(/[\s_.-]+/)
        .filter(Boolean)
        .slice(0, 2)
        .map((part) => part[0].toUpperCase())
        .join('') || 'U';

  const colorClass = deleted
    ? ROLE_STYLES.DELETED
    : ROLE_STYLES[role] || ROLE_STYLES.USER;

  const sizeClass =
    size === 'sm' ? 'h-7 w-7 text-xs' : 'h-9 w-9 text-xs sm:text-sm';

  return (
    <div
      className={`inline-flex shrink-0 items-center justify-center rounded-full font-semibold ring-1 ${sizeClass} ${colorClass}`}
      aria-hidden="true"
    >
      {initials}
    </div>
  );
}
