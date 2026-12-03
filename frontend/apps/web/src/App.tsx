import { Navigate, Route, Routes } from 'react-router-dom';
import { PublicLayout } from './components/layout/PublicLayout';
import { AdminLayout } from './components/layout/AdminLayout';

// Public & Citizen Pages
import { LandingPage } from './pages/LandingPage';
import { LoginPage } from './pages/LoginPage';
// import { AdminLoginPage } from './pages/AdminLoginPage';
import { MobileAppNoticePage } from './pages/voter/MobileAppNoticePage';
import { VerifyOtpPage } from './pages/auth/VerifyOtpPage';
import { ChangePasswordPage } from './pages/auth/ChangePasswordPage';
import { LiveResultsPage } from './pages/LiveResultsPage';
import { VoterLookupPage } from './pages/VoterLookupPage';
import { TallyVerificationPage } from './pages/TallyVerificationPage';
import { VoterProfilePage } from './pages/voter/VoterProfilePage';

// Support Staff Workspace
import { SupportDashboardPage } from './pages/support/SupportDashboardPage';
import { PendingReviewPage } from './pages/support/PendingReviewPage';
import { ReviewDecisionPage } from './pages/support/ReviewDecisionPage';
import { RegisteredIdentitiesPage } from './pages/support/RegisteredIdentitiesPage';

// Admin / Super Admin Pages
import { AdminDashboardPage } from './pages/admin/AdminDashboardPage';
import { CandidateRegistrationPage } from './pages/admin/CandidateRegistrationPage';
import { CandidateListPage } from './pages/admin/CandidateListPage';
import { AssignmentsPage } from './pages/admin/AssignmentsPage';
import { SuperAdminDashboardPage } from './pages/superadmin/SuperAdminDashboardPage';
import { AdminListPage } from './pages/superadmin/AdminListPage';
import { ElectionsPage } from './pages/superadmin/ElectionsPage';
import { OfficesPage } from './pages/superadmin/OfficesPage';
import { PartiesPage } from './pages/superadmin/PartiesPage';
import { PendingCandidatesPage } from './pages/superadmin/PendingCandidatesPage';

// Account Recovery
import {
  RecoveryBiometricPage,
  RecoveryCompletePage,
  RecoveryOtpPage,
  RecoveryStartPage,
} from './features/recovery';

import { SkipToContent } from './components/SkipToContent';
import { useAuthStore } from './store/authStore';
import { SuperAdminVotersPage } from './pages/superadmin/SuperAdminVotersPage';
import { AdminLoginPage } from './pages/AdminLoginPage';

function RequireRole({
  roles,
  children,
  redirectTo,
}: {
  roles: Array<'VOTER' | 'ADMIN' | 'SUPER_ADMIN' | 'SUPPORT'>;
  children: React.ReactNode;
  redirectTo?: string;
}) {
  const isAuthed = useAuthStore((s) => s.isAuthenticated);
  const user = useAuthStore((s) => s.user);
  if (!isAuthed || !user) return <Navigate to="/admin/login" replace />;
  if (!roles.includes(user.role as any)) return <Navigate to={redirectTo ?? '/admin/login'} replace />;
  return <>{children}</>;
}

export function App() {
  return (
    <>
      <SkipToContent />
      <Routes>
        {/* ── Public & Citizen Routes ── */}
        <Route element={<PublicLayout />}>
          <Route path="/" element={<LandingPage />} />
          <Route path="/login" element={<LoginPage />} />
          
          <Route path="/register" element={<MobileAppNoticePage mode="register" />} />
          <Route path="/voter/ballot" element={<MobileAppNoticePage mode="vote" />} />
          <Route path="/voter/vote/:officeId" element={<MobileAppNoticePage mode="vote" />} />
          <Route path="/voter/receipt" element={<MobileAppNoticePage mode="vote" />} />
          <Route path="/voter/profile" element={<VoterProfilePage />} />

          <Route path="/auth/verify-otp" element={<VerifyOtpPage />} />
          <Route path="/auth/change-password" element={<ChangePasswordPage />} />
          <Route path="/results" element={<LiveResultsPage />} />
          <Route path="/lookup" element={<VoterLookupPage />} />
          <Route path="/tally" element={<TallyVerificationPage />} />

          <Route path="/recovery" element={<RecoveryStartPage />} />
          <Route path="/recovery/:recoveryId/otp" element={<RecoveryOtpPage />} />
          <Route path="/recovery/:recoveryId/biometric" element={<RecoveryBiometricPage />} />
          <Route path="/recovery/:recoveryId/complete" element={<RecoveryCompletePage />} />
        </Route>

        {/* ── Direct Admin / Staff Login ── */}
        <Route path="/admin/login" element={<AdminLoginPage />} />

        {/* ── Staff, Admin & Super Admin Workspaces ── */}
        <Route
          element={
            <RequireRole roles={['SUPPORT', 'ADMIN', 'SUPER_ADMIN']} redirectTo="/admin/login">
              <AdminLayout />
            </RequireRole>
          }
        >
          {/* Dedicated Support Workspace */}
          <Route path="/support/dashboard" element={<SupportDashboardPage />} />
          <Route path="/support/identities" element={<RegisteredIdentitiesPage />} />
          <Route path="/support/pending" element={<PendingReviewPage />} />
          <Route path="/support/review/:id" element={<ReviewDecisionPage />} />

          {/* Scoped Electoral Admin Pages */}
          <Route path="/admin" element={<AdminDashboardPage />} />
          <Route path="/admin/candidates" element={<CandidateListPage />} />
          <Route path="/admin/candidates/register" element={<CandidateRegistrationPage />} />
          <Route path="/admin/assignments" element={<AssignmentsPage />} />

          {/* Super Admin Control Center */}
          <Route
            path="/super-admin"
            element={
              <RequireRole roles={['SUPER_ADMIN']} redirectTo="/admin">
                <SuperAdminDashboardPage />
              </RequireRole>
            }
          />
          <Route
            path="/super-admin/admins"
            element={
              <RequireRole roles={['SUPER_ADMIN']} redirectTo="/admin">
                <AdminListPage />
              </RequireRole>
            }
          />
          <Route
            path="/super-admin/elections"
            element={
              <RequireRole roles={['SUPER_ADMIN']} redirectTo="/admin">
                <ElectionsPage />
              </RequireRole>
            }
          />
          <Route
            path="/super-admin/offices"
            element={
              <RequireRole roles={['SUPER_ADMIN']} redirectTo="/admin">
                <OfficesPage />
              </RequireRole>
            }
          />
          <Route
            path="/super-admin/parties"
            element={
              <RequireRole roles={['SUPER_ADMIN']} redirectTo="/admin">
                <PartiesPage />
              </RequireRole>
            }
          />
          <Route
            path="/super-admin/candidates/pending"
            element={
              <RequireRole roles={['SUPER_ADMIN']} redirectTo="/admin">
                <PendingCandidatesPage />
              </RequireRole>
            }
          />

          <Route
  path="/super-admin/voters"
  element={
    <RequireRole roles={['SUPER_ADMIN']} redirectTo="/admin">
      <SuperAdminVotersPage />
    </RequireRole>
  }
/>

        </Route>

        

        {/* Dynamic Dashboard Redirect by Role */}
        <Route
          path="/dashboard"
          element={
            <RequireRole roles={['SUPPORT', 'ADMIN', 'SUPER_ADMIN']} redirectTo="/admin/login">
              <DashboardRedirect />
            </RequireRole>
          }
        />

        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </>
  );
}

function DashboardRedirect() {
  const user = useAuthStore((s) => s.user);
  if (!user) return <Navigate to="/admin/login" replace />;
  if (user.role === 'SUPER_ADMIN') return <Navigate to="/super-admin" replace />;
  
  const isSupport =
    (user.role as string) === 'SUPPORT' ||
    user.email?.toLowerCase().includes('support') ||
    user.email?.toLowerCase().startsWith('verify');

  if (isSupport) return <Navigate to="/support/dashboard" replace />;
  return <Navigate to="/admin" replace />;
}
