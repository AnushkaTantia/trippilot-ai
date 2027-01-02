import { Suspense, useEffect, useLayoutEffect, useRef } from 'react'
import { Outlet, useLocation, useNavigationType } from 'react-router-dom'

import ErrorBoundary from '../components/common/ErrorBoundary'
import Footer from '../components/layout/Footer'
import Header from '../components/layout/Header'
import MobileNavigation from '../components/layout/MobileNavigation'
import OfflineBanner from '../components/layout/OfflineBanner'
import { Loading } from '../components/ui/basics'
import { useAuth } from '../context/AuthContext'
import { expectNewPage } from '../lib/newPage'

/** Header, page and footer. The same for visitors and for people who are signed in. */
function SiteLayout() {
  const { isLoading } = useAuth()
  const { pathname, hash } = useLocation()
  const navigationType = useNavigationType()
  const shownPath = useRef(pathname)

  // Before the effects of the new page, which then finds its heading.
  useLayoutEffect(() => {
    if (shownPath.current !== pathname) expectNewPage()
    shownPath.current = pathname
  }, [pathname])

  // A new page starts at the top, unless the address names a part of it. Going back keeps the place.
  useEffect(() => {
    if (navigationType === 'PUSH' && !hash) window.scrollTo({ top: 0, behavior: 'instant' })
  }, [pathname, hash, navigationType])

  return (
    <div className={`flex min-h-screen flex-col print:block print:pb-0 ${isLoading ? '' : 'pb-16 md:pb-0'}`}>
      <a
        href="#content"
        className="sr-only z-50 rounded-lg bg-white px-4 py-2 font-semibold text-brand-900 focus:not-sr-only focus:absolute focus:left-4 focus:top-4"
      >
        Skip to the content
      </a>
      <div className="contents print:hidden">
        <Header />
        <OfflineBanner />
      </div>
      <main id="content" tabIndex={-1} className="flex-1 outline-none">
        <ErrorBoundary resetKey={pathname}>
          <Suspense
            fallback={
              <div className="mx-auto max-w-6xl px-4 py-10 sm:px-6">
                <Loading cards={2} />
              </div>
            }
          >
            <Outlet />
          </Suspense>
        </ErrorBoundary>
      </main>
      <div className="contents print:hidden">
        <Footer />
        {!isLoading && <MobileNavigation />}
      </div>
    </div>
  )
}

export default SiteLayout
