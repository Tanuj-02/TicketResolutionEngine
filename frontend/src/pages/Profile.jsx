import { Link } from 'react-router-dom';
import { useSelector } from 'react-redux';
import { PageTitle } from '../components/UI';
import { displayName, initials } from '../components/format';
import Icon from '../components/Icon';
export default function Profile() {
  const user = useSelector(state => state.auth.user);
  return <>
    <PageTitle eyebrow="YOUR SPACE" title="My profile" description="Your account and your place in the workspace." />
    <div className="profile-grid">
      <section className="panel profile-summary">
        <div className="profile-cover" />
        <span className="avatar profile-avatar">
          {initials(user.username)}
        </span>
        <h2>
          {displayName(user.username)}
        </h2>
        <p className="muted">
          {user.email}
        </p>
        <span className="role-pill">
          <Icon name="shield" size={15} />
          {user.role === 'USER' ? 'Team member' : user.role === 'AGENT' ? 'Support agent' : 'Administrator'}
        </span>
        <p className="profile-note">A little less friction.<br />A little more forward.</p>
      </section>
      <section className="panel">
        <div className="panel-heading">
          <div>
            <h2>Account details</h2>
            <p>The information associated with your sign-in.</p>
          </div>
          <Icon name="user" />
        </div>
        <dl className="account-details">
          <div>
            <dt>Username</dt>
            <dd>
              {user.username}
            </dd>
          </div>
          <div>
            <dt>Email address</dt>
            <dd>
              {user.email}
            </dd>
          </div>
          <div>
            <dt>User ID</dt>
            <dd>#{user.userId}</dd>
          </div>
          <div>
            <dt>Workspace role</dt>
            <dd>
              {user.role}
            </dd>
          </div>
        </dl>
        <div className="info-note">
          <Icon name="shield" />
          <p>Your administrator manages account roles. Profile editing and password changes are not available in this workspace yet.</p>
        </div>
        <Link to="/settings/appearance" className="button button-secondary mt-5"><Icon name="sun" size={17} />Personalize your workspace</Link>
      </section>
    </div>
  </>;
}
