import { lazy, Suspense } from 'react'
import { Route } from 'react-router'
import { FocusFrame } from './frames.tsx'

const Kit = lazy(() => import('./KitPage.tsx'))

/** Every component on one page, at /kit. Only in development and in the build that Playwright tests. */
export const kitRoute =
  import.meta.env.DEV || import.meta.env.VITE_KIT ? (
    <Route element={<FocusFrame />}>
      <Route
        path="kit"
        element={
          <Suspense>
            <Kit />
          </Suspense>
        }
      />
    </Route>
  ) : null
