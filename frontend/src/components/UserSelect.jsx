import { useState } from 'react';
import { useUsersQuery } from '../app/api';
import { Alert } from './UI';
import { displayName } from './format';

// The UI shows people by name and email; only their IDs are sent to the API.
export default function UserSelect({ value, onChange, agentsOnly = false }) {
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const { data, isFetching, error } = useUsersQuery({
    search, page, role: agentsOnly ? 'AGENT' : undefined, enabled: agentsOnly ? true : undefined,
  });
  const users = data?.content || [];
  const options = value && !users.some(user => user.id === value.id) ? [value, ...users] : users;

  return <div className="user-select">
    <input type="search" aria-label={agentsOnly ? 'Search agents by name or email' : 'Search users by name or email'}
      placeholder="Search by name or email…" value={search}
      onChange={event => { setSearch(event.target.value); setPage(0); }} />
    <select aria-label={agentsOnly ? 'Select an agent' : 'Select a user'} required
      value={value?.id || ''} disabled={isFetching || Boolean(error)}
      onChange={event => onChange(options.find(user => user.id === Number(event.target.value)) || null)}>
      <option value="">{isFetching ? 'Loading people…' : agentsOnly ? 'Choose an agent' : 'Choose a user'}</option>
      {options.map(user => <option key={user.id} value={user.id}>
        {displayName(user.username)} — {user.email} ({user.role}{user.enabled ? '' : ', disabled'})
      </option>)}
    </select>
    <Alert error={error} />
    {!isFetching && !error && !users.length && <p className="field-hint">No matching {agentsOnly ? 'enabled agents' : 'users'} found.</p>}
    {data && data.totalPages > 1 && <div className="pagination mt-3">
      <button type="button" className="button button-secondary button-small" disabled={page === 0 || isFetching} onClick={() => setPage(page - 1)}>Previous</button>
      <span>{page + 1} / {data.totalPages}</span>
      <button type="button" className="button button-secondary button-small" disabled={data.last || isFetching} onClick={() => setPage(page + 1)}>Next</button>
    </div>}
  </div>;
}
