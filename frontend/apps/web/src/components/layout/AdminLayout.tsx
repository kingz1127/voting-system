import { useState } from 'react';
import { NavLink, Outlet, Link, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { useAuthStore } from '../../store/authStore';
import { ThemeToggle } from '../ThemeToggle';
import { voterAdminApi } from '../../api/voterAdminApi';

export function AdminLayout() {
  const [collapsed, setCollapsed] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);
  const [bellOpen, setBellOpen] = useState(false);

  const user = useAuthStore((s) => s.user);
  const setSubRole = useAuthStore((s) => s.setSubRole);
  const logout = useAuthStore((s) => s.logout);
  const navigate = useNavigate();

  const isSuperAdmin = user?.role === 'SUPER_ADMIN';
  const isSupport =
    !isSuperAdmin &&
    (user?.subRole === 'SUPPORT' ||
      user?.email?.toLowerCase().includes('support') ||
      localStorage.getItem('nv.user.subRole') === 'SUPPORT');

  const pendingCandidatesQuery = useQuery({
    queryKey: ['candidates', 'pending-count'],
    queryFn: () => Promise.resolve([]),
    enabled: isSuperAdmin,
  });

  const pendingVotersQuery = useQuery({
    queryKey: ['voters', 'pending-count'],
    queryFn: () => voterAdminApi.listPendingVoters(),
    enabled: isSupport || isSuperAdmin,
    refetchInterval: 15_000,
  });

  const pendingCandidateCount = pendingCandidatesQuery.data?.length ?? 0;
  const pendingVoterCount = pendingVotersQuery.data?.length ?? 0;

  function handleLogout() {
    logout();
    navigate('/admin/login', { replace: true });
  }

  function handleToggleWorkspace() {
    const next = isSupport ? 'ADMIN' : 'SUPPORT';
    setSubRole(next);
    navigate(next === 'SUPPORT' ? '/support/dashboard' : '/admin');
  }

  // ── 3 DISTINCT SIDEBAR CONFIGURATIONS ──
  const navSections = isSuperAdmin
    ? [
        {
          title: 'Executive Overview',
          items: [
            { label: 'Executive Dashboard', to: '/super-admin', icon: '📊' },
            { label: 'Live Election Returns', to: '/results', icon: '📈' },
          ],
        },
        {
          title: 'Electoral Architecture',
          items: [
            { label: 'Election Cycles', to: '/super-admin/elections', icon: '🗓️' },
            { label: 'Offices & Contests', to: '/super-admin/offices', icon: '🏛️' },
            { label: 'Political Parties', to: '/super-admin/parties', icon: '🚩' },
            { label: 'Staff & Admin Users', to: '/super-admin/admins', icon: '👥' },
          ],
        },
        {
          title: 'Governance & National Registers',
          items: [
            {
              label: 'Candidate Approvals',
              to: '/super-admin/candidates/pending',
              icon: '✅',
              badge: pendingCandidateCount,
            },
            { label: 'All Registered Candidates', to: '/admin/candidates', icon: '📋' },
            {
              label: 'Approved Voters Registry',
              to: '/super-admin/voters',
              icon: '🗳️',
            },
          ],
        },
      ]
    : isSupport
    ? [
        {
          title: 'Support Verification Desk',
          items: [
            { label: 'Support Dashboard', to: '/support/dashboard', icon: '📊' },
            { label: 'Live Results Stream', to: '/results', icon: '📈' },
          ],
        },
        {
          title: 'Voter Accreditation',
          items: [
            { label: 'Registered Citizens', to: '/support/identities', icon: '🪪' },
            {
              label: 'Voter Review Queue',
              to: '/support/pending',
              icon: '🔍',
              badge: pendingVoterCount,
            },
            { label: 'Audit Hash Chain', to: '/tally', icon: '⛓️' },
          ],
        },
      ]
    : [
        {
          title: 'Overview',
          items: [
            { label: 'Admin Dashboard', to: '/admin', icon: '📊' },
            { label: 'Live Results', to: '/results', icon: '📈' },
          ],
        },
        {
          title: 'Jurisdiction',
          items: [{ label: 'My Scope', to: '/admin/assignments', icon: '🎯' }],
        },
        {
          title: 'Candidate Operations',
          items: [
            { label: 'Candidates in Scope', to: '/admin/candidates', icon: '📋' },
            { label: 'Register New Candidate', to: '/admin/candidates/register', icon: '➕' },
          ],
        },
      ];

  const roleTitle = isSuperAdmin
    ? 'Super Administrator'
    : isSupport
    ? 'Support Verification Desk'
    : 'Scoped Electoral Admin';

  const brandLink = isSuperAdmin
    ? '/super-admin'
    : isSupport
    ? '/support/dashboard'
    : '/admin';

  return (
    <div className="min-h-screen flex bg-surface dark:bg-surface-dark text-text dark:text-gray-100 transition-colors">
      {/* Sidebar for Desktop */}
      <aside
        className={`hidden md:flex flex-col border-r border-border dark:border-surface-borderDark bg-surface-raised dark:bg-surface-raisedDark transition-all duration-300 ${
          collapsed ? 'w-20' : 'w-64'
        }`}
      >
        {/* Brand Bar */}
        <div className="h-16 px-4 flex items-center justify-between border-b border-border dark:border-surface-borderDark">
          {!collapsed && (
            <Link to={brandLink} className="flex items-center gap-2 no-underline">
              <span className="w-8 h-8 rounded-md bg-primary flex items-center justify-center text-white font-bold text-sm shadow-sm">
                NV
              </span>
              <div className="flex flex-col">
                <span className="font-bold text-sm text-text dark:text-white leading-tight">Admin Console</span>
                <span className="text-[10px] text-primary font-bold uppercase tracking-wider">
                  {roleTitle}
                </span>
              </div>
            </Link>
          )}
          <button
            type="button"
            onClick={() => setCollapsed(!collapsed)}
            aria-label="Toggle sidebar collapse"
            className="p-1.5 rounded-md hover:bg-gray-100 dark:hover:bg-gray-800 text-text-muted"
          >
            {collapsed ? '→' : '←'}
          </button>
        </div>

        {/* Navigation Sections */}
        <div className="flex-1 overflow-y-auto py-4 px-3 space-y-6">
          {navSections.map((sec) => (
            <div key={sec.title}>
              {!collapsed && (
                <p className="px-3 text-[10px] uppercase font-bold text-text-muted dark:text-gray-400 tracking-wider mb-2">
                  {sec.title}
                </p>
              )}
              <div className="space-y-1">
                {sec.items.map((item) => (
                  <NavLink
                    key={item.to}
                    to={item.to}
                    end={item.to === '/admin' || item.to === '/super-admin' || item.to === '/support/dashboard'}
                    className={({ isActive }) =>
                      `flex items-center justify-between px-3 py-2.5 rounded-md text-sm font-medium transition-colors ${
                        isActive
                          ? 'bg-primary text-white font-semibold shadow-sm'
                          : 'text-text-muted dark:text-gray-300 hover:bg-gray-100 dark:hover:bg-gray-800 hover:text-text dark:hover:text-white'
                      }`
                    }
                    title={collapsed ? item.label : undefined}
                  >
                    <div className="flex items-center gap-3">
                      <span className="text-base">{item.icon}</span>
                      {!collapsed && <span>{item.label}</span>}
                    </div>

                    {!collapsed && item.badge !== undefined && item.badge > 0 && (
                      <span className="text-[10px] px-1.5 py-0.5 rounded-full bg-danger text-white font-bold">
                        {item.badge}
                      </span>
                    )}
                  </NavLink>
                ))}
              </div>
            </div>
          ))}
        </div>

        {/* Footer info & Logout */}
        <div className="p-3 border-t border-border dark:border-surface-borderDark flex flex-col gap-2">
          {/* Clean Full-width Switcher when sidebar is expanded */}
          {!collapsed && !isSuperAdmin && (
            <button
              type="button"
              onClick={handleToggleWorkspace}
              className="w-full py-1.5 px-2 rounded-md text-xs font-bold border border-primary text-primary hover:bg-primary-subtle dark:hover:bg-primary-darkSubtle transition-colors"
            >
              {isSupport ? '⇄ Switch to Electoral Admin' : '⇄ Switch to Support Desk'}
            </button>
          )}

          <div className="flex items-center justify-between">
            {!collapsed && (
              <span className="text-xs text-text-muted dark:text-gray-400 font-mono truncate max-w-[140px]">
                {user?.id ? `${user.id.slice(0, 8)}…` : 'Admin'}
              </span>
            )}
            <ThemeToggle />
          </div>

          <button
            type="button"
            onClick={handleLogout}
            className="w-full flex items-center justify-center gap-2 py-2 px-3 rounded-md bg-danger-subtle hover:bg-red-100 dark:bg-red-950/40 dark:hover:bg-red-950/60 text-danger text-xs font-semibold transition-colors"
          >
            <span>🚪</span>
            {!collapsed && <span>Sign Out</span>}
          </button>
        </div>
      </aside>

      {/* Main Content Area */}
      <div className="flex-1 flex flex-col min-w-0 overflow-hidden">
        {/* Top Header */}
        <header className="h-16 border-b border-border dark:border-surface-borderDark bg-surface-raised dark:bg-surface-raisedDark flex items-center justify-between px-4 md:px-6">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => setMobileOpen(!mobileOpen)}
              className="md:hidden p-2 rounded-md border border-border dark:border-surface-borderDark text-text dark:text-white"
            >
              ☰
            </button>
            <h2 className="text-lg font-bold text-text dark:text-white truncate">
              {isSuperAdmin
                ? 'Super Administrator Suite'
                : isSupport
                ? 'Voter Verification & Support Desk'
                : 'Electoral Administration Workspace'}
            </h2>
          </div>

          <div className="flex items-center gap-3">
            {/* Top Bar Workspace Switcher */}
            {!isSuperAdmin && (
              <button
                type="button"
                onClick={handleToggleWorkspace}
                className="hidden sm:inline-flex items-center gap-1.5 text-xs font-bold px-3 py-1.5 rounded-md border border-primary text-primary hover:bg-primary-subtle dark:hover:bg-primary-darkSubtle transition-all shadow-xs"
              >
                <span>⇄</span>
                <span>{isSupport ? 'Switch to Electoral Admin' : 'Switch to Support Desk'}</span>
              </button>
            )}

            {/* Notification Bell */}
            <div className="relative">
              <button
                type="button"
                onClick={() => setBellOpen(!bellOpen)}
                className="relative p-2 rounded-md hover:bg-gray-100 dark:hover:bg-gray-800 text-text dark:text-white transition-colors"
                title={isSuperAdmin ? 'Candidate Approvals' : 'Pending Voter Queue'}
              >
                <span className="text-xl">🔔</span>
                {isSuperAdmin && pendingCandidateCount > 0 && (
                  <span className="absolute top-1 right-1 w-4 h-4 bg-danger text-white text-[10px] font-bold rounded-full flex items-center justify-center animate-pulse">
                    {pendingCandidateCount}
                  </span>
                )}
                {isSupport && pendingVoterCount > 0 && (
                  <span className="absolute top-1 right-1 w-4 h-4 bg-danger text-white text-[10px] font-bold rounded-full flex items-center justify-center animate-pulse">
                    {pendingVoterCount}
                  </span>
                )}
              </button>

              {bellOpen && (
                <div className="absolute right-0 mt-2 w-80 bg-white dark:bg-surface-raisedDark border border-border dark:border-surface-borderDark rounded-lg shadow-xl p-4 space-y-3 z-50">
                  {isSuperAdmin ? (
                    <>
                      <div className="flex items-center justify-between border-b border-border dark:border-surface-borderDark pb-2">
                        <span className="text-xs font-bold uppercase tracking-wider text-text dark:text-white">
                          Candidate Approvals
                        </span>
                        <span className="text-[10px] px-2 py-0.5 rounded-full bg-amber-100 text-amber-800 dark:bg-amber-950 dark:text-amber-300 font-bold">
                          {pendingCandidateCount} Pending
                        </span>
                      </div>
                      <p className="text-xs text-text-muted dark:text-gray-300">
                        {pendingCandidateCount === 0
                          ? 'All candidate applications reviewed.'
                          : `${pendingCandidateCount} candidate nominations require certification.`}
                      </p>
                      <Link
                        to="/super-admin/candidates/pending"
                        onClick={() => setBellOpen(false)}
                        className="block text-center text-xs font-bold py-2 bg-primary text-white rounded-md hover:bg-primary-hover no-underline"
                      >
                        Review Pending Candidates →
                      </Link>
                    </>
                  ) : (
                    <>
                      <div className="flex items-center justify-between border-b border-border dark:border-surface-borderDark pb-2">
                        <span className="text-xs font-bold uppercase tracking-wider text-text dark:text-white">
                          Voter Queue Alert
                        </span>
                        <span className="text-[10px] px-2 py-0.5 rounded-full bg-amber-100 text-amber-800 dark:bg-amber-950 dark:text-amber-300 font-bold">
                          {pendingVoterCount} In Queue
                        </span>
                      </div>
                      <p className="text-xs text-text-muted dark:text-gray-300">
                        {pendingVoterCount === 0
                          ? 'Voter queue is clear.'
                          : `${pendingVoterCount} registrations awaiting biometric verification.`}
                      </p>
                      <Link
                        to="/support/pending"
                        onClick={() => setBellOpen(false)}
                        className="block text-center text-xs font-bold py-2 bg-primary text-white rounded-md hover:bg-primary-hover no-underline"
                      >
                        Open Review Queue →
                      </Link>
                    </>
                  )}
                </div>
              )}
            </div>

            <Link
              to="/tally"
              className="hidden sm:inline-flex text-xs font-semibold px-2.5 py-1.5 rounded-md border border-border dark:border-surface-borderDark hover:bg-gray-100 dark:hover:bg-gray-800 no-underline text-text dark:text-white"
            >
              Audit Hash Chain
            </Link>

            <div className="hidden sm:flex items-center gap-2">
              <span className="w-2.5 h-2.5 rounded-full bg-emerald-500 animate-pulse"></span>
              <span className="text-xs font-medium text-text-muted dark:text-gray-300">Gateway Connected</span>
            </div>
          </div>
        </header>

        {/* Content Body */}
        <main className="flex-1 overflow-y-auto p-4 sm:p-6 lg:p-8">
          <Outlet />
        </main>
      </div>

      {/* Mobile Drawer */}
      {mobileOpen && (
        <div
          className="fixed inset-0 z-50 bg-black/50 md:hidden flex"
          onClick={() => setMobileOpen(false)}
        >
          <div
            className="w-64 bg-surface-raised dark:bg-surface-raisedDark h-full flex flex-col p-4 shadow-xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between pb-4 border-b border-border dark:border-surface-borderDark">
              <span className="font-bold text-primary">{roleTitle}</span>
              <button
                onClick={() => setMobileOpen(false)}
                className="text-text dark:text-white text-lg p-1"
              >
                ✕
              </button>
            </div>
            <div className="flex-1 py-4 space-y-4 overflow-y-auto">
              {!isSuperAdmin && (
                <button
                  type="button"
                  onClick={() => {
                    handleToggleWorkspace();
                    setMobileOpen(false);
                  }}
                  className="w-full mb-2 py-2 px-3 text-xs font-bold rounded-md bg-primary-subtle text-primary border border-primary"
                >
                  {isSupport ? '⇄ Switch to Electoral Admin' : '⇄ Switch to Support Desk'}
                </button>
              )}

              {navSections.map((sec) => (
                <div key={sec.title} className="space-y-1">
                  <p className="text-[10px] uppercase font-bold text-text-muted dark:text-gray-400">{sec.title}</p>
                  {sec.items.map((i) => (
                    <Link
                      key={i.to}
                      to={i.to}
                      onClick={() => setMobileOpen(false)}
                      className="flex items-center justify-between px-3 py-2 rounded-md text-sm font-medium hover:bg-gray-100 dark:hover:bg-gray-800 text-text dark:text-white no-underline"
                    >
                      <div className="flex items-center gap-2">
                        <span>{i.icon}</span>
                        <span>{i.label}</span>
                      </div>
                      {i.badge !== undefined && i.badge > 0 && (
                        <span className="text-[10px] px-1.5 py-0.5 rounded-full bg-danger text-white font-bold">
                          {i.badge}
                        </span>
                      )}
                    </Link>
                  ))}
                </div>
              ))}
            </div>

            <div className="pt-2 border-t border-border dark:border-surface-borderDark space-y-2">
              <div className="flex justify-between items-center px-1">
                <span className="text-xs text-text-muted dark:text-gray-400 font-mono truncate max-w-[140px]">
                  {user?.id ? `${user.id.slice(0, 8)}…` : 'Admin'}
                </span>
                <ThemeToggle />
              </div>
              <button
                onClick={handleLogout}
                className="w-full py-2 bg-danger-subtle text-danger font-semibold rounded-md text-sm"
              >
                Sign Out
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}