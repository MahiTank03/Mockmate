import { Route, Routes } from 'react-router-dom';
import { ProtectedRoute } from './auth/ProtectedRoute';
import { AppShell } from './components/shell/AppShell';
import ComingSoon from './pages/ComingSoon';
import DashboardPage from './pages/DashboardPage';
import DesignPreview from './pages/DesignPreview';
import HistoryPage from './pages/HistoryPage';
import InterviewPage from './pages/InterviewPage';
import JdPage from './pages/JdPage';
import LandingPage from './pages/LandingPage';
import LoginPage from './pages/LoginPage';
import OnboardingPage from './pages/OnboardingPage';
import PracticePage from './pages/PracticePage';
import PrivacyPage from './pages/PrivacyPage';
import ReportPage from './pages/ReportPage';
import ResumePage from './pages/ResumePage';
import SettingsPage from './pages/SettingsPage';
import SignupPage from './pages/SignupPage';

export default function App() {
  return (
    <Routes>
      <Route path="/" element={<LandingPage />} />
      <Route path="/design" element={<DesignPreview />} />
      <Route path="/privacy" element={<PrivacyPage />} />
      <Route path="/signup" element={<SignupPage />} />
      <Route path="/login" element={<LoginPage />} />
      <Route
        path="/onboarding"
        element={
          <ProtectedRoute allowIncompleteOnboarding>
            <OnboardingPage />
          </ProtectedRoute>
        }
      />
      <Route
        path="/session/:id"
        element={
          <ProtectedRoute>
            <InterviewPage />
          </ProtectedRoute>
        }
      />

      <Route
        element={
          <ProtectedRoute>
            <AppShell />
          </ProtectedRoute>
        }
      >
        <Route path="/dashboard" element={<DashboardPage />} />
        <Route path="/practice" element={<PracticePage />} />
        <Route path="/session/:id/report" element={<ReportPage />} />
        <Route path="/resume" element={<ResumePage />} />
        <Route path="/history" element={<HistoryPage />} />
        <Route path="/jd" element={<JdPage />} />
        <Route path="/settings" element={<SettingsPage />} />
      </Route>

      <Route path="*" element={<ComingSoon title="Page not found" />} />
    </Routes>
  );
}