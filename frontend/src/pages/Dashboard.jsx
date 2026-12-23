import { Link } from 'react-router-dom';
import { useSelector } from 'react-redux';
import { useTicketsQuery } from '../app/api';
import { Alert, Badge, Loading, Empty, PageTitle } from '../components/UI';
import { displayName, dateLabel } from '../components/format';
import Icon from '../components/Icon';
export default function Dashboard() {
  const user = useSelector(state => state.auth.user);
  const {
    data,
    isLoading,
    error
  } = useTicketsQuery({
    role: user.role
  });
  const tickets = Array.isArray(data) ? data : data?.content || [];
  const total = Array.isArray(data) ? data.length : data?.totalElements || 0;
  const active = tickets.filter(ticket => !['RESOLVED', 'CLOSED'].includes(ticket.status));
  const solved = tickets.filter(ticket => ['RESOLVED', 'CLOSED'].includes(ticket.status));
  return <>
    <PageTitle eyebrow="YOUR DAY, WITH A LITTLE MORE CLARITY" title={`Hello, ${displayName(user.username).split(' ')[0]}.`} description="Here’s what’s happening in your workspace." action={user.role === 'USER' && <Link className="button button-primary" to="/tickets/new"><Icon name="plus" />New ticket</Link>} />
    <Alert error={error} />
    <section className="overview-banner">
      <div>
        <span className="banner-label"><span className="live-dot" />THE SUPPORT CONTROL CENTER</span>
        <h2>Your team.<br />On top of every issue.</h2>
        <p>
          {user.role === 'AGENT' ? 'Your next resolution starts with a closer look.' : user.role === 'ADMIN' ? 'Give every ticket the attention and ownership it needs.' : 'Something in the way? Your support team is here to help.'}
        </p>
        <Link to={user.role === 'AGENT' ? '/incidents' : '/tickets'} className="banner-link">
          {user.role === 'AGENT' ? 'Open my incidents' : 'Explore your tickets'} <Icon name="arrow" size={18} /></Link>
      </div>
      <div className="banner-graphic" aria-hidden="true">
        <div className="orbit orbit-one" />
        <div className="orbit orbit-two" />
        <div className="orbit-center">
          <Icon name="ticket" size={45} />
        </div>
        <span className="orbit-spark">
          <Icon name="spark" size={24} />
        </span>
        <span className="orbit-check">
          <Icon name="check" size={25} />
        </span>
      </div>
    </section>
    <div className="stats-grid">
      {[{
        title: 'Total tickets',
        value: total,
        icon: 'ticket',
        label: 'Available to your account'
      }, {
        title: 'Active in this view',
        value: active.length,
        icon: 'clock',
        label: `${tickets.length} recent tickets loaded`
      }, {
        title: 'Solved in this view',
        value: solved.length,
        icon: 'check',
        label: 'Resolved or closed'
      }].map(stat => <article className="stat-card" key={stat.title}>
        <div className="stat-label">
          {stat.title}
          <span>
            <Icon name={stat.icon} size={18} />
          </span>
        </div>
        <strong>
          {isLoading ? '—' : stat.value}
        </strong>
        <p>
          {stat.label}
        </p>
      </article>)}
    </div>
    <div className="dashboard-grid">
      <section className="panel">
        <div className="panel-heading">
          <div>
            <h2>Recent tickets</h2>
            <p>A quick look at your latest requests.</p>
          </div>
          <Link to="/tickets" className="text-link">View all <Icon name="arrow" size={16} /></Link>
        </div>
        {isLoading ? <Loading /> : !tickets.length ? <Empty /> : <div className="recent-list">
          {tickets.slice(0, 5).map(ticket => <Link key={ticket.id} to={`/tickets/${ticket.id}`} className="recent-ticket">
            <span className="ticket-glyph">
              <Icon name="ticket" />
            </span>
            <div className="min-w-0 flex-1">
              <small>
                {ticket.ticketCode}
                <span>· {dateLabel(ticket.createdAt)}</span>
              </small>
              <h3>
                {ticket.title}
              </h3>
            </div>
            <Badge value={ticket.status} />
            <Icon name="chevron" size={15} />
          </Link>)}
        </div>}
      </section>
      <aside className="insight-card">
        <span className="insight-icon">
          <Icon name="spark" size={25} />
        </span>
        <span className="eyebrow">KNOWLEDGE THAT TRAVELS</span>
        <h2>The fix might<br />already be here.</h2>
        <p>Every solved ticket adds a little more know-how. Open a ticket to see suggestions based on related past resolutions.</p>
        <Link to={user.role === 'ADMIN' ? '/knowledge' : '/tickets'} className="text-link">
          {user.role === 'ADMIN' ? 'Explore solved tickets' : 'Find your next step'}
          <Icon name="arrow" size={17} />
        </Link>
        <div className="insight-decoration" aria-hidden="true">[ ↗ ]</div>
      </aside>
    </div>
  </>;
}
