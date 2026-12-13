import { Sun, Moon } from 'lucide-react'
import { useTheme } from '../../context/theme'
import { Button } from './Button'

export function ThemeToggle({ compact = false }) {
  const { theme, toggleTheme } = useTheme()
  const Icon = theme === 'dark' ? Sun : Moon
  const label = theme === 'dark' ? 'Light mode' : 'Dark mode'
  return <Button variant="secondary" aria-label={label} title={label} onClick={toggleTheme}><Icon size={17} />{!compact && label}</Button>
}
