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
import ForgotPasswordPage from './pages/ForgotPasswordPage'
import ResetPasswordPage from './pages/ResetPasswordPage'
import AccountPage from './pages/AccountPage'
import GoodbyePage from './pages/GoodbyePage'
import DevicesPage from './pages/DevicesPage'
import TravellersPage from './pages/TravellersPage'
import NotFoundPage from './pages/NotFoundPage'
import CreditsPage from './pages/CreditsPage'

// Pages with a map are loaded when they are opened, which keeps the first load small.
// So are texts that few people read.
const HelpPage = lazy(() => import('./pages/HelpPage'))
const ContactPage = lazy(() => import('./pages/ContactPage'))
const PrivacyPage = lazy(() => import('./pages/PrivacyPage'))
const TermsPage = lazy(() => import('./pages/TermsPage'))
const CancellationsPage = lazy(() => import('./pages/CancellationsPage'))
const DestinationsPage = lazy(() => import('./pages/DestinationsPage'))
const PlanTripPage = lazy(() => import('./pages/PlanTripPage'))
const TripDetailsPage = lazy(() => import('./pages/TripDetailsPage'))
const TripSheetPage = lazy(() => import('./pages/TripSheetPage'))
const AdminPage = lazy(() => import('./pages/AdminPage'))
const DemoReceiptPage = lazy(() => import('./pages/DemoReceiptPage'))

function App() {
  return (
    <Routes>
      <Route element={<SiteLayout />}>
        <Route path="/" element={<LandingPage />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />
        <Route path="/forgot-password" element={<ForgotPasswordPage />} />
        <Route path="/reset-password" element={<ResetPasswordPage />} />
        <Route path="/goodbye" element={<GoodbyePage />} />
        <Route path="/credits" element={<CreditsPage />} />
        <Route path="/help" element={<HelpPage />} />
        <Route path="/contact" element={<ContactPage />} />
        <Route path="/privacy" element={<PrivacyPage />} />
        <Route path="/terms" element={<TermsPage />} />
        <Route path="/cancellations" element={<CancellationsPage />} />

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
          <Route path="/travellers" element={<TravellersPage />} />
          <Route path="/account" element={<AccountPage />} />
          <Route path="/devices" element={<DevicesPage />} />
          <Route path="/trips" element={<TripsPage />} />
          <Route path="/trips/new" element={<CreateTripPage />} />
          <Route path="/trips/:tripId/edit" element={<EditTripPage />} />
          <Route path="/trips/:tripId" element={<TripDetailsPage />} />
          <Route path="/trips/:tripId/sheet" element={<TripSheetPage />} />
          <Route path="/admin/*" element={<AdminPage />} />
          <Route path="/trips/:tripId/receipt" element={<DemoReceiptPage />} />
        </Route>

        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  )
}

export default App
