import {useState} from 'react';
import {Link, NavLink, Outlet, useLocation, useNavigate} from 'react-router-dom';
import {useSelector, useDispatch} from 'react-redux';
import {logout} from '../features/auth/authSlice';
import authService from '../features/auth/authService';
import {api} from '../app/api';
import {useTheme} from '../context/ThemeContext';
import Icon from './Icon';
import {displayName, initials} from './format';

export function Brand() {
    return <Link to="/" className="brand">
    <span className="brand-mark">
      <Icon name="ticket" size={23}/>
    </span>
        <span>resolve<span className="brand-period">.</span><small>TICKET RESOLUTION ENGINE</small></span>
    </Link>;
}

export function Footer() {
    return <footer className="footer">
        <span>© {new Date().getFullYear()} Resolve. A little less friction.</span>
        <div>
            <Link to="/">Home</Link>
            <Link to="/settings/appearance">Appearance</Link>
            <span className="footer-signature">Made for better work <span>↗</span></span>
        </div>
    </footer>;
}

export default function Layout() {
    const [open, setOpen] = useState(false);
    const user = useSelector(state => state.auth.user);
    const dispatch = useDispatch();
    const navigate = useNavigate();
    const location = useLocation();
    const {
        theme,
        setTheme
    } = useTheme();
    const links = [{
        to: '/dashboard',
        name: 'Overview',
        icon: 'grid'
    }, {
        to: '/tickets',
        name: user?.role === 'AGENT' ? 'Assigned tickets' : 'Tickets',
        icon: 'ticket'
    },...(user?.role === 'AGENT' ? [{
      to: '/incidents',
      name: 'My Incidents',
      icon: 'shield'
    }] : []), ...(user?.role === 'ADMIN' ? [{
        to: '/knowledge',
        name: 'Solved library',
        icon: 'book'
    }, {
        to: '/admin/sla-escalations',
        name: 'SLA Escalations',
        icon: 'clock'
    }, {
        to: '/admin/routing',
        name: 'Routing setup',
        icon: 'spark'
    }, {
        to: '/admin/routing-diagnostics',
        name: 'Routing diagnostics',
        icon: 'search'
    }, {
        to: '/admin',
        name: 'Administration',
        icon: 'shield'
    }] : []), {
        to: '/profile',
        name: 'My profile',
        icon: 'user'
    }, {
        to: '/settings/appearance',
        name: 'Appearance',
        icon: 'sun'
    }];

    function signOut() {
        authService.logout();
        dispatch(logout());
        dispatch(api.util.resetApiState());
        navigate('/login', {
            replace: true
        });
    }

    const current = [...links]
        .filter(link => location.pathname === link.to || location.pathname.startsWith(`${link.to}/`))
        .sort((a, b) => b.to.length - a.to.length)[0];
    return <div className="app-shell">
        <a className="skip-link" href="#main-content">Skip to content</a>
        {open && <button className="sidebar-backdrop" aria-label="Close navigation" onClick={() => setOpen(false)}/>}
        <aside className={`sidebar ${open ? 'sidebar-open' : ''}`}>
            <div className="sidebar-brand">
                <Brand/>
                <button className="icon-button mobile-only" aria-label="Close navigation"
                        onClick={() => setOpen(false)}>
                    <Icon name="close"/>
                </button>
            </div>
            <div className="workspace-label">
                <span className="workspace-avatar">R</span>
                <div>Resolve workspace<small>{user?.role?.replaceAll('_', ' ')} access</small></div>
                <span className="workspace-dot"/>
            </div>
            <p className="nav-label">WORKSPACE</p>
            <nav aria-label="Main navigation">
                {links.map(link => <NavLink key={link.to} to={link.to} end={link.to === '/admin'} onClick={() => setOpen(false)} className={({
                                                                                                                      isActive
                                                                                                                  }) => `nav-item ${isActive ? 'active' : ''}`}>
                    <Icon name={link.icon}/>
                    <span>
            {link.name}
          </span>
                    {link.to === '/tickets' && <span className="nav-shortcut">↗</span>}
                </NavLink>)}
            </nav>
            <div className="sidebar-bottom">
                <div className="sidebar-note">
                    <Icon name="spark"/>
                    <h3>A head start on every fix.</h3>
                    <p>Find suggestions from previously solved tickets right inside your ticket.</p>
                </div>
                <button className="nav-item w-full" onClick={signOut}><Icon name="logout"/>Sign out</button>
                <Link to="/profile" className="sidebar-profile">
          <span className="avatar">
            {initials(user?.username)}
          </span>
                    <span>
            <strong>
              {displayName(user?.username)}
            </strong>
            <small>
              {user?.email}
            </small>
          </span>
                    <Icon name="chevron" size={16}/>
                </Link>
            </div>
        </aside>
        <div className="main-shell">
            <header className="topbar">
                <div className="flex items-center gap-3">
                    <button className="icon-button mobile-only" aria-label="Open navigation" aria-expanded={open}
                            onClick={() => setOpen(true)}>
                        <Icon name="menu"/>
                    </button>
                    <span className="breadcrumb">Workspace <span>/</span> <strong>
              {current?.name || 'Ticket details'}
            </strong></span>
                </div>
                <div className="flex items-center gap-3">
          <span className="topbar-date">
            {new Intl.DateTimeFormat('en', {
                weekday: 'short',
                month: 'short',
                day: 'numeric'
            }).format(new Date())}
          </span>
                    <button className="icon-button" aria-label="Toggle light and dark theme"
                            onClick={() => setTheme(document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark')}>
                        <Icon name={theme === 'system' ? 'monitor' : theme === 'dark' ? 'sun' : 'moon'}/>
                    </button>
                    <Link to="/profile" className="avatar avatar-small" aria-label="Open profile">
                        {initials(user?.username)}
                    </Link>
                </div>
            </header>
            <main id="main-content" className="workspace-main">
                <Outlet/>
            </main>
            <Footer/>
        </div>
    </div>;
}
