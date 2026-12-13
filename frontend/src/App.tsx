import { Route, Routes } from 'react-router-dom';
import { ProtectedRoute } from './auth/ProtectedRoute';
import { AppShell } from './components/shell/AppShell';
import ComingSoon from './pages/ComingSoon';
import DashboardPlaceholder from './pages/DashboardPlaceholder';
import DesignPreview from './pages/DesignPreview';
import LandingPage from './pages/LandingPage';
import LoginPage from './pages/LoginPage';
import OnboardingPage from './pages/OnboardingPage';
import SectionPlaceholder from './pages/SectionPlaceholder';
import SignupPage from './pages/SignupPage';

export default function App() {
  return (
    <Routes>
      <Route path="/" element={<LandingPage />} />
      <Route path="/design" element={<DesignPreview />} />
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

      {/* Every logged-in page lives inside the shell: sidebar + top bar. */}
      <Route
        element={
          <ProtectedRoute>
            <AppShell />
          </ProtectedRoute>
        }
      >
        <Route path="/dashboard" element={<DashboardPlaceholder />} />
        <Route
          path="/practice"
          element={<SectionPlaceholder title="Choose a round" text="Questions are built from your confirmed resume." />}
        />
        <Route
          path="/resume"
          element={<SectionPlaceholder title="Your resume" text="Upload your resume and check what we found." />}
        />
        <Route
          path="/history"
          element={<SectionPlaceholder title="Past sessions" text="Your finished sessions will be listed here." />}
        />
        <Route
          path="/jd"
          element={<SectionPlaceholder title="Match a job description" text="See which required skills your resume already covers." />}
        />
        <Route
          path="/settings"
          element={<SectionPlaceholder title="Settings" text="Your profile, privacy and data controls." />}
        />
      </Route>

      <Route path="*" element={<ComingSoon title="Page not found" />} />
    </Routes>
  );
}