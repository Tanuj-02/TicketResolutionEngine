import { useEffect, useState } from 'react';
import { ThemeContext } from './ThemeContext';
export default function ThemeProvider({
  children
}) {
  const [theme, setTheme] = useState(() => {
    const saved = localStorage.getItem('tre-theme');
    return ['light', 'dark', 'system'].includes(saved) ? saved : 'system';
  });
  useEffect(() => {
    const media = window.matchMedia('(prefers-color-scheme: dark)');
    const applyTheme = () => {
      document.documentElement.dataset.theme = theme === 'system' ? media.matches ? 'dark' : 'light' : theme;
      localStorage.setItem('tre-theme', theme);
    };
    applyTheme();
    media.addEventListener('change', applyTheme);
    return () => media.removeEventListener('change', applyTheme);
  }, [theme]);
  return <ThemeContext.Provider value={{
    theme,
    setTheme
  }}>
    {children}
  </ThemeContext.Provider>;
}
