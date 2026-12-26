import { Suspense } from 'react'
import { Outlet } from 'react-router-dom'
import { Hint } from '../components/ui/basics'
import Sidebar, { MobileNavigation } from '../components/layout/Sidebar'
import Topbar from '../components/layout/Topbar'

function AppLayout() {
  return (
    <div className="flex min-h-screen bg-slate-50">
      <Sidebar />

      <div className="flex min-w-0 flex-1 flex-col">
        <Topbar />

        <main className="w-full flex-1 p-4 pb-24 sm:p-6 sm:pb-24 lg:p-8">
          <Suspense fallback={<Hint>Loading...</Hint>}>
            <Outlet />
          </Suspense>
        </main>
      </div>

      <MobileNavigation />
    </div>
  )
}

export default AppLayout
