import Icon from './Icon';
import { errorMessage } from '../app/api';
export function Badge({
  value
}) {
  return <span className={`badge badge-${value?.toLowerCase() || 'default'}`}>
    <span className="badge-dot" />
    {value?.replaceAll('_', ' ') || 'Not set'}
  </span>;
}
export function Alert({
  error,
  children,
  success = false
}) {
  if (!error && !children) return null;
  return <div role={success ? 'status' : 'alert'} className={`alert ${success ? 'alert-success' : ''}`}>
    {children || errorMessage(error)}
  </div>;
}
export function Loading({
  text = 'Loading your workspace…'
}) {
  return <div className="loading" role="status">
    <span className="spinner" />
    {text}
  </div>;
}
export function Empty({
  title = 'A clear desk. A fresh start.',
  text = 'Your tickets will appear here.',
  action
}) {
  return <div className="empty-state">
    <div className="empty-icon">
      <Icon name="ticket" size={30} />
    </div>
    <h3>
      {title}
    </h3>
    <p>
      {text}
    </p>
    {action}
  </div>;
}
export function PageTitle({
  eyebrow,
  title,
  description,
  action
}) {
  return <div className="page-title">
    <div>
      <p className="eyebrow">
        {eyebrow}
      </p>
      <h1>
        {title}
      </h1>
      {description && <p className="muted mt-2">
        {description}
      </p>}
    </div>
    {action}
  </div>;
}
