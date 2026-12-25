import '@fontsource-variable/atkinson-hyperlegible-next/wght.css'
import './styles/layers.css'
import './styles/fonts.css'
import './styles/tokens.css'
import './styles/base.css'
import './ui/ui.css'
import { QueryClientProvider } from '@tanstack/react-query'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { createBrowserRouter } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { App } from './app/App.tsx'
import { BrokenPage } from './app/BrokenPage.tsx'
import { registerServiceWorker, reloadAfterRelease } from './app/serviceWorker.ts'
import { applyTheme, currentTheme } from './domain/theme.ts'
import { createQueryClient } from './queries/queries.ts'

applyTheme(currentTheme())
reloadAfterRelease()

const router = createBrowserRouter([{ path: '*', element: <App />, errorElement: <BrokenPage /> }])
const root = document.getElementById('root')
if (!root) throw new Error('index.html has no #root')

createRoot(root).render(
  <StrictMode>
    <QueryClientProvider client={createQueryClient()}>
      <RouterProvider router={router} />
    </QueryClientProvider>
  </StrictMode>,
)
registerServiceWorker()
