import { Link } from 'react-router-dom';
import { useSelector } from 'react-redux';
import { Brand, Footer } from '../components/Layout';
import Icon from '../components/Icon';
export default function Home() {
  const signedIn = useSelector(state => state.auth.isAuthenticated);
  return <div className="home-page">
    <header className="public-nav">
      <Brand />
      <nav>
        <a href="#how-it-works">How it works</a>
        <Link to={signedIn ? '/dashboard' : '/login'} className="button button-primary">
          {signedIn ? 'Open workspace' : 'Sign in'}
          <Icon name="arrow" size={17} />
        </Link>
      </nav>
    </header>
    <main>
      <section className="home-hero">
        <div className="hero-copy">
          <span className="pill"><span className="live-dot" />YOUR IT SUPPORT, UNDER CONTROL</span>
          <h1>Support without<br />the <em>slowdown.</em></h1>
          <p>From the first report to the final fix, give every issue a clear path. One workspace for your team, your tickets, and the knowledge that helps you move on.</p>
          <div className="flex flex-wrap gap-3">
            <Link to={signedIn ? '/dashboard' : '/register'} className="button button-primary button-large">
              {signedIn ? 'Go to your workspace' : 'Create your account'}
              <Icon name="arrow" size={18} />
            </Link>
            <a href="#how-it-works" className="button button-secondary button-large">Take a closer look</a>
          </div>
          <div className="hero-caption">
            <span className="mini-avatars">
              <b>IT</b>
              <b>HR</b>
              <b>OP</b>
            </span>
            <span>One place to get work flowing again.</span>
          </div>
        </div>
        <div className="hero-art" aria-label="Illustration of a ticket moving from reported to resolved">
          <div className="art-grid" />
          <span className="floating-label"><span className="live-dot" />Every issue has a next step</span>
          <div className="demo-window">
            <div className="demo-top">
              <span className="demo-dots">● ● ●</span>
              <span>YOUR WORKSPACE</span>
              <Icon name="grid" size={15} />
            </div>
            <div className="demo-body">
              <span className="eyebrow">A CLEARER PATH TO THE FIX</span>
              <h2>From issue to impact.</h2>
              <div className="demo-ticket">
                <span className="demo-ticket-icon">
                  <Icon name="ticket" />
                </span>
                <div>
                  <small>LOGIN ISSUES · EXAMPLE TICKET</small>
                  <strong>Let’s get you signed in again.</strong>
                </div>
              </div>
              <div className="demo-progress">
                <span><i />Reported</span>
                <span><i />In progress</span>
                <span><i />Resolved</span>
              </div>
              <div className="demo-suggestion">
                <Icon name="spark" />
                <div>
                  <strong>A little knowledge goes a long way.</strong>
                  <p>Suggestions informed by previously solved tickets, right when you need them.</p>
                </div>
              </div>
              <div className="demo-bottom">
                <span>Clarity at every step</span>
                <span className="text-accent">That’s resolve. ↗</span>
              </div>
            </div>
          </div>
          <div className="art-stamp">
            <Icon name="check" size={23} />
            <div>Made for progress<small>One ticket at a time</small></div>
          </div>
        </div>
      </section>
      <section id="how-it-works" className="home-features">
        <div>
          <p className="eyebrow">THE WAY WORK SHOULD FLOW</p>
          <h2>One workspace.<br />Zero loose ends.</h2>
        </div>
        {[{
          n: '01',
          icon: 'ticket',
          title: 'Tell us what’s happening',
          text: 'Describe the issue, choose its category, and set the priority. Your request has a home.'
        }, {
          n: '02',
          icon: 'user',
          title: 'Get the right support',
          text: 'Admins assign work. Agents investigate and keep the ticket moving, with a clear status.'
        }, {
          n: '03',
          icon: 'spark',
          title: 'Build on what worked',
          text: 'Use past resolutions for suggested next steps, then capture the fix for the next person.'
        }].map(item => <article key={item.n}>
          <div className="feature-number">
            <Icon name={item.icon} />
            <span>
              {item.n}
            </span>
          </div>
          <h3>
            {item.title}
          </h3>
          <p>
            {item.text}
          </p>
        </article>)}
      </section>
    </main>
    <Footer />
  </div>;
}
