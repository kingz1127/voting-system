import { Navigate, Route, Routes } from 'react-router-dom';
import { LandingPage } from './pages/LandingPage';
import { LoginPage } from './pages/LoginPage';
import { AdminLoginPage } from './pages/AdminLoginPage';
import { VerifyOtpPage } from './pages/auth/VerifyOtpPage';
import { PendingReviewPage } from './pages/support/PendingReviewPage';
import { ReviewDecisionPage } from './pages/support/ReviewDecisionPage';
import { BallotPage } from './pages/voter/BallotPage';
import { VoteConfirmPage } from './pages/voter/VoteConfirmPage';
import { VoteReceiptPage } from './pages/voter/VoteReceiptPage';
import { LiveResultsPage } from './pages/LiveResultsPage';
import { AdminDashboardPage } from './pages/admin/AdminDashboardPage';
import { SuperAdminDashboardPage } from './pages/superadmin/SuperAdminDashboardPage';
import { useAuthStore } from './store/authStore';

function RequireRole({
  roles,
  children,
  redirectTo,
}: {
  roles: Array<'VOTER' | 'ADMIN' | 'SUPER_ADMIN'>;
  children: React.ReactNode;
  redirectTo?: string;
}) {
  const isAuthed = useAuthStore((s) => s.isAuthenticated);
  const user = useAuthStore((s) => s.user);
  if (!isAuthed || !user) return <Navigate to="/login" replace />;
  if (!roles.includes(user.role)) return <Navigate to={redirectTo ?? '/login'} replace />;
  return <>{children}</>;
}

export function App() {
  return (
    <Routes>
      <Route path="/" element={<LandingPage />} />
      <Route path="/login" element={<LoginPage />} />
      <Route path="/admin/login" element={<AdminLoginPage />} />
      <Route path="/auth/verify-otp" element={<VerifyOtpPage />} />
      <Route path="/results" element={<LiveResultsPage />} />

      <Route
        path="/dashboard"
        element={
          <RequireRole roles={['VOTER', 'ADMIN', 'SUPER_ADMIN']}>
            <DashboardRedirect />
          </RequireRole>
        }
      />

      <Route
        path="/support/pending"
        element={
          <RequireRole roles={['ADMIN', 'SUPER_ADMIN']}>
            <PendingReviewPage />
          </RequireRole>
        }
      />
      <Route
        path="/support/review/:id"
        element={
          <RequireRole roles={['ADMIN', 'SUPER_ADMIN']}>
            <ReviewDecisionPage />
          </RequireRole>
        }
      />

      <Route
        path="/admin"
        element={
          <RequireRole roles={['ADMIN']} redirectTo="/super-admin">
            <AdminDashboardPage />
          </RequireRole>
        }
      />
      <Route
        path="/super-admin"
        element={
          <RequireRole roles={['SUPER_ADMIN']} redirectTo="/admin">
            <SuperAdminDashboardPage />
          </RequireRole>
        }
      />

      <Route
        path="/voter/ballot"
        element={
          <RequireRole roles={['VOTER']} redirectTo="/dashboard">
            <BallotPage />
          </RequireRole>
        }
      />
      <Route
        path="/voter/vote/:officeId"
        element={
          <RequireRole roles={['VOTER']} redirectTo="/dashboard">
            <VoteConfirmPage />
          </RequireRole>
        }
      />
      <Route
        path="/voter/receipt"
        element={
          <RequireRole roles={['VOTER']} redirectTo="/dashboard">
            <VoteReceiptPage />
          </RequireRole>
        }
      />

      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}

function DashboardRedirect() {
  const user = useAuthStore((s) => s.user);
  if (!user) return <Navigate to="/login" replace />;
  if (user.role === 'SUPER_ADMIN') return <Navigate to="/super-admin" replace />;
  if (user.role === 'ADMIN') return <Navigate to="/admin" replace />;
  return <Navigate to="/voter/ballot" replace />;
}