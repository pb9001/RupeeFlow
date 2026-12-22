import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { Toaster } from 'react-hot-toast'
import { ThemeProvider } from './context/ThemeContext'
import { AuthProvider } from './context/AuthContext'
import './styles/theme.css'
import './index.css'
import './styles/components.css'
import { BrowserRouter } from 'react-router-dom'
import { AppRoutes } from './routes/AppRoutes'
import { BackendStartupGate } from './components/BackendStartupGate'

const toastOptions = {
  style: { background: 'var(--surface)', color: 'var(--text)', border: '1px solid var(--border)' },
  success: { iconTheme: { primary: 'var(--positive)', secondary: 'var(--surface)' } },
  error: { iconTheme: { primary: 'var(--expense)', secondary: 'var(--surface)' } },
}

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <ThemeProvider>
      <BackendStartupGate><BrowserRouter><AuthProvider><AppRoutes /></AuthProvider></BrowserRouter></BackendStartupGate>
      <Toaster position="bottom-center" toastOptions={toastOptions} />
    </ThemeProvider>
  </StrictMode>,
)
