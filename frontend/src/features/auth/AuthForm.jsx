import { useEffect, useState } from 'react';
import { useDispatch, useSelector } from 'react-redux';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { loginUser, registerUser, clearAuthError, clearSessionMessage } from './authSlice';
import { Brand } from '../../components/Layout';
import Icon from '../../components/Icon';
export default function AuthForm({
  register = false
}) {
  const dispatch = useDispatch();
  const navigate = useNavigate();
  const location = useLocation();
  const {
    isLoading,
    error,
    sessionMessage,
    isAuthenticated
  } = useSelector(state => state.auth);

  const rawFrom = location.state?.from;
  const returnPath =
    rawFrom?.pathname && !['/login', '/register'].includes(rawFrom.pathname)
      ? `${rawFrom.pathname}${rawFrom.search || ''}`
      : '/dashboard';
  const [form, setForm] = useState({
    email: '',
    username: '',
    password: '',
    confirmPassword: ''
  });
  const [localError, setLocalError] = useState('');
  const [created, setCreated] = useState(false);
  useEffect(() => {
    dispatch(clearAuthError());
  }, [dispatch, register]);
  function change(event) {
    setForm({
      ...form,
      [event.target.name]: event.target.value
    });
  }
  function fillDemo(email) {
    setForm({
      ...form,
      email,
      password: 'Pass@123'
    });
    setLocalError('');
    dispatch(clearAuthError());
  }
  async function submit(event) {
    event.preventDefault();
    setLocalError('');
    dispatch(clearSessionMessage());
    if (register && form.password !== form.confirmPassword) {
      setLocalError('The passwords do not match. Please try again.');
      return;
    }
    try {
      if (register) {
        await dispatch(registerUser({
          username: form.username,
          email: form.email,
          password: form.password
        })).unwrap();
        setCreated(true);
      } else {
        await dispatch(loginUser({
          email: form.email,
          password: form.password
        })).unwrap();
        navigate(returnPath, { replace: true });
      }
    } catch {/* Redux keeps the API error for the message below. */}
  }
  if (isAuthenticated) return <Navigate to={returnPath} replace />;
  return <div className="auth-page">
    <aside className="auth-story">
      <Brand />
      <div>
        <p className="eyebrow">YOUR SUPPORT CONTROL CENTER</p>
        <h1>Less downtime.<br />More <em>done.</em></h1>
        <p>Track every issue. Put knowledge to work.<br />Keep your team moving.</p>
        <div className="auth-quote">
          <Icon name="grid" size={32} />
          <p>Every ticket is a chance to make<br />someone’s day a little easier.</p>
        </div>
      </div>
      <span className="auth-story-footer">TICKET RESOLUTION ENGINE · BUILT FOR YOUR TEAM</span>
    </aside>
    <main className="auth-main">
      <Link to="/" className="back-link auth-back">← Back to home</Link>
      <div className="auth-form-wrap">
        {created ? <div className="auth-success">
          <span className="empty-icon">
            <Icon name="check" size={30} />
          </span>
          <h1>You’re all set.</h1>
          <p>Your account is ready. Sign in to create your first ticket.</p>
          <Link to="/login" className="button button-primary">Continue to sign in<Icon name="arrow" size={17} /></Link>
        </div> : <>
          <p className="eyebrow">
            {register ? 'MAKE YOURSELF AT HOME' : 'YOUR WORKSPACE IS WAITING'}
          </p>
          <h1>
            {register ? 'A fresh start.' : 'Welcome back.'}
          </h1>
          <p className="muted mt-3 mb-7">
            {register ? 'Create an account and let’s get work flowing.' : 'Sign in to pick up where you left off.'}
          </p>
          {!register && <section className="demo-access" aria-label="Demo account autofill">
            <div className="demo-access-label">EXPLORE THE WORKSPACE<span>Demo accounts</span></div>
            <div className="demo-role-buttons">
              {[{
                role: 'User',
                email: 'rohan.desai@example.com',
                icon: 'user'
              }, {
                role: 'Admin',
                email: 'aarav.sharma@example.com',
                icon: 'shield'
              }, {
                role: 'Agent',
                email: 'arjun.rao@example.com',
                icon: 'ticket'
              }].map(demo => <button type="button" key={demo.role} onClick={() => fillDemo(demo.email)} className={form.email === demo.email ? 'demo-selected' : ''}>
                <Icon name={demo.icon} size={17} />
                <span>Login as {demo.role}</span>
              </button>)}
            </div>
            <p>Select a role to fill the credentials, then click Sign in.</p>
          </section>}
          <form onSubmit={submit}>
            {register && <>
              <label htmlFor="username">Username</label>
              <input id="username" name="username" autoComplete="username" value={form.username} onChange={change} required minLength={3} maxLength={40} pattern="[a-zA-Z0-9_]+" title="Use letters, numbers, and underscores." placeholder="e.g. Priya_Menon" />
            </>}
            <label htmlFor="email">Email address</label>
            <input id="email" name="email" type="email" autoComplete={register ? 'email' : 'username'} value={form.email} onChange={change} required maxLength={150} placeholder="you@company.com" />
            <label htmlFor="password">Password</label>
            <input id="password" name="password" type="password" autoComplete={register ? 'new-password' : 'current-password'} value={form.password} onChange={change} required minLength={register ? 8 : undefined} maxLength={72} pattern={register ? '(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9])(?=.*[@$!%*?&]).{8,72}' : undefined} title={register ? 'Use 8–72 characters with uppercase, lowercase, a number, and a special character (@$!%*?&).' : undefined} placeholder="Enter your password" />
            {register && <>
              <p className="field-hint">8–72 characters, including upper and lowercase letters, a number, and a special character.</p>
              <label htmlFor="confirmPassword">Confirm password</label>
              <input id="confirmPassword" name="confirmPassword" type="password" autoComplete="new-password" value={form.confirmPassword} onChange={change} required placeholder="Enter your password again" />
            </>}
            {(localError || error || (!register && sessionMessage)) && <p role="alert" className="alert">
              {localError || error || sessionMessage}
            </p>}
            <button disabled={isLoading} className="button button-primary w-full mt-6">
              {isLoading ? 'Please wait…' : register ? 'Create account' : 'Sign in'}
              {!isLoading && <Icon name="arrow" size={18} />}
            </button>
          </form>
          <p className="auth-switch">
            {register ? 'Already part of the team?' : 'New around here?'}
            <Link to={register ? '/login' : '/register'}>
              {register ? 'Sign in' : 'Create an account'}
            </Link>
          </p>
          <div className="auth-security"><Icon name="shield" size={16} />Your team. Your workspace. A clearer path.</div>
        </>}
      </div>
    </main>
  </div>;
}
