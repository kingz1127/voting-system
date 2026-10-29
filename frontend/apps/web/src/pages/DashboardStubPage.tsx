import { useNavigate } from 'react-router-dom';
import { useAuthStore } from '../store/authStore';
import { Button } from '../components/Button';
import { Disclaimer } from '../components/Disclaimer';
import { colors, spacing, typography } from '../../../../src/theme';

export function DashboardStubPage() {
  const navigate = useNavigate();
  const user = useAuthStore((s) => s.user);
  const logout = useAuthStore((s) => s.logout);

  if (!user) {
    // Router guard normally prevents this; safety net.
    navigate('/login', { replace: true });
    return null;
  }

  return (
    <main style={{ maxWidth: 720, margin: '0 auto', padding: spacing[8], fontFamily: typography.fontFamily.regular }}>
      <h1 style={{ marginTop: 0 }}>Welcome, {user.fullName}</h1>
      <p style={{ color: colors.textMuted }}>
        You are signed in as <strong>{user.role.replace('_', ' ').toLowerCase()}</strong>.
      </p>
      <div style={{ margin: `${spacing[4]}px 0` }}>
        <Disclaimer compact />
      </div>
      <p style={{ color: colors.textMuted, fontSize: typography.size.sm }}>
        The role-specific dashboard is delivered in Phase 4. This screen exists so the login flow
        has a real destination and no fake data is shown.
      </p>
      <Button variant="secondary" onClick={() => { logout(); navigate('/login', { replace: true }); }}>
        Sign out
      </Button>
    </main>
  );
}