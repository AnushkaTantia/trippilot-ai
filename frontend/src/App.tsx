import { lazy } from 'react'
import { Route, Routes } from 'react-router-dom'

import PublicLayout from './layouts/PublicLayout'
import AppLayout from './layouts/AppLayout'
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

// Pages with a map are loaded when they are opened, which keeps the first load small.
const DestinationsPage = lazy(() => import('./pages/DestinationsPage'))
const PlanTripPage = lazy(() => import('./pages/PlanTripPage'))
const TripDetailsPage = lazy(() => import('./pages/TripDetailsPage'))

function App() {
  return (
    <Routes>
      {/* Public routes */}
      <Route element={<PublicLayout />}>
        <Route path="/" element={<LandingPage />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />
      </Route>

      {/* Protected application routes */}
      <Route element={<ProtectedRoute />}>
        <Route element={<AppLayout />}>
          <Route path="/dashboard" element={<DashboardPage />} />
          <Route path="/plan/:sessionId?" element={<PlanTripPage />} />
          <Route path="/join/:invitation" element={<JoinTripPage />} />
          <Route path="/preferences" element={<PreferencesPage />} />
          <Route path="/trips" element={<TripsPage />} />
          <Route path="/trips/new" element={<CreateTripPage />} />
          <Route path="/trips/:tripId/edit" element={<EditTripPage />} />
          <Route path="/trips/:tripId" element={<TripDetailsPage />} />
          <Route path="/destinations" element={<DestinationsPage />} />
        </Route>
      </Route>
    </Routes>
  )
}

export default App
