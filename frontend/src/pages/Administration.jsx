import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useDispatch, useSelector } from 'react-redux';
import { useUpdateRoleMutation, useCreateCategoryMutation, useCategoriesQuery, api } from '../app/api';
import { logout } from '../features/auth/authSlice';
import authService from '../features/auth/authService';
import { Alert, PageTitle, Loading } from '../components/UI';
import Icon from '../components/Icon';
import UserSelect from '../components/UserSelect';
export default function Administration() {
  const user = useSelector(state => state.auth.user);
  const dispatch = useDispatch();
  const navigate = useNavigate();
  const [selectedUser, setSelectedUser] = useState(null);
  const [role, setRole] = useState('USER');
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [confirmRole, setConfirmRole] = useState(false);
  const [roleMessage, setRoleMessage] = useState('');
  const [categoryMessage, setCategoryMessage] = useState('');
  const [updateRole, roleState] = useUpdateRoleMutation();
  const [createCategory, categoryState] = useCreateCategoryMutation();
  const {
    data: categories = [],
    isLoading,
    error
  } = useCategoriesQuery();
  async function saveRole(event) {
    event.preventDefault();
    setRoleMessage('');
    if (!selectedUser) return;
    if (!confirmRole) {
      setConfirmRole(true);
      return;
    }
    try {
      const updated = await updateRole({
        id: selectedUser.id,
        role
      }).unwrap();
      setRoleMessage(`${updated.username} (${updated.email}) now has the ${updated.role} role.`);
      setSelectedUser({ ...selectedUser, ...updated });
      setConfirmRole(false);
      if (selectedUser.id === user.userId && role !== 'ADMIN') {
        authService.logout();
        dispatch(logout());
        dispatch(api.util.resetApiState());
        navigate('/login', {
          replace: true
        });
      }
    } catch {/* Display the API error below. */}
  }
  async function saveCategory(event) {
    event.preventDefault();
    setCategoryMessage('');
    try {
      const category = await createCategory({
        name: name.trim(),
        description: description.trim()
      }).unwrap();
      setCategoryMessage(`${category.name} is ready to use.`);
      setName('');
      setDescription('');
    } catch {/* Display the API error below. */}
  }
  return <>
    <PageTitle eyebrow="A WELL-RUN WORKSPACE" title="Administration" description="Give people the right access and tickets the right home." />
    <div className="admin-grid">
      <form className="panel admin-form" onSubmit={saveRole}>
        <span className="form-icon">
          <Icon name="shield" />
        </span>
        <h2>Manage a user’s role</h2>
        <p className="muted">Find a person by name or email. Role changes take effect on their next request.</p>
        <p className="field-label">Choose a person</p>
        <UserSelect value={selectedUser} onChange={person => {
          setSelectedUser(person);
          if (person) setRole(person.role);
          setConfirmRole(false);
          setRoleMessage('');
        }} />
        <label htmlFor="role">Workspace role</label>
        <select id="role" value={role} onChange={event => {
          setRole(event.target.value);
          setConfirmRole(false);
        }}>
          <option value="USER">User — create and track own tickets</option>
          <option value="AGENT">Agent — work on assigned tickets</option>
          <option value="ADMIN">Admin — manage workspace access</option>
        </select>
        {confirmRole && selectedUser && <div className="info-note mt-4">Change {selectedUser.username.replaceAll('_', ' ')} ({selectedUser.email}) to {role}? Admin access allows managing other users. Changing your own role may sign you out.</div>}
        <Alert error={roleState.error} />
        <Alert success>
          {roleMessage}
        </Alert>
        <div className="flex gap-3 mt-5">
          <button disabled={roleState.isLoading || !selectedUser || role === selectedUser.role} className="button button-primary">
            {roleState.isLoading ? 'Updating…' : confirmRole ? 'Confirm role change' : 'Review role change'}
          </button>
          {confirmRole && <button type="button" className="button button-secondary" onClick={() => setConfirmRole(false)}>Cancel</button>}
        </div>
      </form>
      <form className="panel admin-form" onSubmit={saveCategory}>
        <span className="form-icon">
          <Icon name="book" />
        </span>
        <h2>Create a category</h2>
        <p className="muted">Group similar issues so past resolutions can help with new requests.</p>
        <label htmlFor="categoryName">Category name</label>
        <input id="categoryName" required maxLength={100} value={name} onChange={event => setName(event.target.value)} placeholder="e.g. Software access" />
        <label htmlFor="categoryDescription">Description</label>
        <textarea id="categoryDescription" rows={3} maxLength={500} value={description} onChange={event => setDescription(event.target.value)} placeholder="What kind of issues belong here?" />
        <Alert error={categoryState.error} />
        <Alert success>
          {categoryMessage}
        </Alert>
        <button disabled={categoryState.isLoading || !name.trim()} className="button button-primary mt-5">
          {categoryState.isLoading ? 'Creating…' : 'Create category'}
          <Icon name="plus" size={17} />
        </button>
      </form>
    </div>
    <section className="panel mt-6">
      <div className="panel-heading">
        <div>
          <h2>Workspace categories</h2>
          <p>The starting point for better organized support.</p>
        </div>
        <span className="count-pill">
          {categories.length}
        </span>
      </div>
      <Alert error={error} />
      {isLoading ? <Loading /> : <div className="category-grid">
        {categories.map(category => <article key={category.id}>
          <Icon name="book" size={20} />
          <div>
            <h3>
              {category.name}
            </h3>
            <p>
              {category.description || 'No description added.'}
            </p>
            <small>Category #{category.id}</small>
          </div>
        </article>)}
      </div>}
    </section>
  </>;
}
