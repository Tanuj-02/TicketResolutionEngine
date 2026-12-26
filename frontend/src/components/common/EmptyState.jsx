import Icon from '../Icon';

export default function EmptyState({
  title = 'No incidents assigned to you.',
  description = 'Incidents assigned to you will appear here.',
  iconName = 'ticket',
  action = null,
}) {
  return (
    <div className="panel">
      <div className="empty-state">
        <div className="empty-icon">
          <Icon name={iconName} size={30} />
        </div>
        <h3>{title}</h3>
        {description && <p>{description}</p>}
        {action && <div className="mt-4">{action}</div>}
      </div>
    </div>
  );
}
