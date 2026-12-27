import { lazy } from 'react'
import { Route, Routes } from 'react-router-dom'

import SiteLayout from './layouts/SiteLayout'
import ProtectedRoute from './components/common/ProtectedRoute'

import LandingPage from './pages/LandingPage'
import LoginPage from './pages/LoginPage'
import RegisterPage from './pages/RegisterPage'
import DashboardPage from './pages/DashboardPage'
import TripsPage from './pages/TripsPage'
import CreateTripPage from './pages/CreateTripPage'
import EditTripPage from './pages/EditTripPage'
import JoinTripPage from './pages/JoinTripPage'
import PreferencesPage from './pages/PreferencesPage'
import NotFoundPage from './pages/NotFoundPage'
import CreditsPage from './pages/CreditsPage'

// Pages with a map are loaded when they are opened, which keeps the first load small.
const DestinationsPage = lazy(() => import('./pages/DestinationsPage'))
const PlanTripPage = lazy(() => import('./pages/PlanTripPage'))
const TripDetailsPage = lazy(() => import('./pages/TripDetailsPage'))

function App() {
  return (
    <Routes>
      <Route element={<SiteLayout />}>
        <Route path="/" element={<LandingPage />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />
        <Route path="/credits" element={<CreditsPage />} />

        {/* For everyone, but the pages do more for people who are signed in */}
        <Route element={<ProtectedRoute isOpen />}>
          <Route path="/plan/:sessionId?" element={<PlanTripPage />} />
          <Route path="/plan/guest/:guestKey" element={<PlanTripPage />} />
          <Route path="/destinations" element={<DestinationsPage />} />
        </Route>

        {/* Only for people who are signed in */}
        <Route element={<ProtectedRoute />}>
          <Route path="/dashboard" element={<DashboardPage />} />
          <Route path="/join/:invitation" element={<JoinTripPage />} />
          <Route path="/preferences" element={<PreferencesPage />} />
          <Route path="/trips" element={<TripsPage />} />
          <Route path="/trips/new" element={<CreateTripPage />} />
          <Route path="/trips/:tripId/edit" element={<EditTripPage />} />
          <Route path="/trips/:tripId" element={<TripDetailsPage />} />
        </Route>

        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  )
}

export default App
