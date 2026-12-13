import { useTheme } from '../context/ThemeContext';
import { PageTitle } from '../components/UI';
import Icon from '../components/Icon';
export default function Appearance() {
  const {
    theme,
    setTheme
  } = useTheme();
  return <>
    <PageTitle eyebrow="MAKE YOURSELF AT HOME" title="Appearance" description="A workspace that feels right, day or night." />
    <section className="panel settings-panel">
      <h2>Choose your theme</h2>
      <p className="muted mt-2">Saved on this browser and applied across your workspace.</p>
      <fieldset className="theme-grid">
        <legend className="sr-only">Workspace theme</legend>
        {[{
          value: 'light',
          name: 'Light',
          icon: 'sun',
          description: 'Fresh, bright, and focused.'
        }, {
          value: 'dark',
          name: 'Dark',
          icon: 'moon',
          description: 'A softer glow for late hours.'
        }, {
          value: 'system',
          name: 'System',
          icon: 'monitor',
          description: 'Follow your device settings.'
        }].map(option => <label key={option.value} className={`theme-option ${theme === option.value ? 'selected' : ''}`}>
          <input type="radio" name="theme" value={option.value} checked={theme === option.value} onChange={() => setTheme(option.value)} />
          <div className={`theme-preview preview-${option.value}`}>
            <div />
            <section>
              <i />
              <i />
              <i />
              <article>
                <b />
                <b />
              </article>
            </section>
          </div>
          <div className="theme-name">
            <Icon name={option.icon} size={18} />
            <strong>
              {option.name}
            </strong>
            <span className="radio-check">
              {theme === option.value && <Icon name="check" size={13} />}
            </span>
          </div>
          <p>
            {option.description}
          </p>
        </label>)}
      </fieldset>
      <div className="info-note">
        <Icon name="check" />
        <p>Your choice is applied immediately. No need to save.</p>
      </div>
    </section>
  </>;
}
