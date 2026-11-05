

import { Link, Navigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import { useAuthStore } from '../../store/authStore';
import { voterApi } from '../../api/voterApi';
import { electionApi } from '../../api/electionApi';
import { normalizeApiError } from '../../api/client';
import { Disclaimer } from '../../components/Disclaimer';
import { config } from '../../constants/config';

export function AdminDashboardPage() {
  const reduce = useReducedMotion();
  const user = useAuthStore((s) => s.user);

  // ── IF USER IS SUPPORT, REDIRECT TO SUPPORT DASHBOARD IMMEDIATELY ──
  const isSupport =
    (user?.role as string) === 'SUPPORT' ||
    (user as any)?.email?.toLowerCase().includes('support');

  if (isSupport) {
    return <Navigate to="/support/dashboard" replace />;
  }

  // Queries for standard scoped admin
  const queueQuery = useQuery({
    queryKey: ['admin', 'queue-count'],
    queryFn: () => voterApi.listPendingReview(0, 1),
    refetchInterval: 30_000,
  });

  const cyclesQuery = useQuery({
    queryKey: ['admin', 'cycles'],
    queryFn: () => electionApi.listCycles(),
    staleTime: 60_000,
  });

  if (!user) {
    return (
      <div className="p-6 text-center">
        <p className="text-text-muted dark:text-gray-400">Not signed in.</p>
        <Link to="/admin/login" className="text-primary font-semibold">Sign in here</Link>
      </div>
    );
  }

  const currentCycle =
    cyclesQuery.data?.find((c) => c.status === 'ACTIVE') ??
    cyclesQuery.data?.find((c) => c.status === 'SCHEDULED') ??
    cyclesQuery.data?.[0];

  return (
    <motion.div
      initial={reduce ? false : { opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.25 }}
      className="max-w-6xl mx-auto space-y-6"
    >
      {/* Header */}
      <div>
        <div className="inline-flex items-center gap-2 px-2.5 py-0.5 rounded-pill bg-primary-subtle dark:bg-primary-darkSubtle text-primary font-bold text-xs uppercase tracking-wider mb-2">
          Scoped Administrator Portal
        </div>
        <h1 className="text-3xl font-extrabold text-text dark:text-white tracking-tight">
          Welcome back
        </h1>
        <p className="text-sm text-text-muted dark:text-gray-400 mt-1">
          Monitor your assigned jurisdiction, review voter identity applications, and register candidates.
        </p>
      </div>

      <Disclaimer compact />

      {/* Quick Access for Support Staff */}
      <div className="p-4 rounded-lg border-2 border-primary bg-primary-subtle dark:bg-primary-darkSubtle flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3 shadow-xs">
        <div>
          <span className="font-bold text-sm text-text dark:text-white block">
            Voter Identity Accreditation Desk
          </span>
          <span className="text-xs text-text-muted dark:text-gray-300">
            Assigned to review 3D facial liveness and approve voter registrations?
          </span>
        </div>
        <Link
          to="/support/dashboard"
          className="btn-primary text-xs whitespace-nowrap font-bold"
        >
          Open Support Workspace →
        </Link>
      </div>

      {/* Metrics Row */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
        {/* Pending Verification Card */}
        <div className="card dark:bg-surface-raisedDark dark:border-surface-borderDark flex flex-col justify-between">
          <div>
            <span className="text-xs font-bold text-text-muted dark:text-gray-400 uppercase tracking-wider">
              Pending Verification Queue
            </span>
            {queueQuery.isPending ? (
              <div className="h-9 w-16 bg-gray-200 dark:bg-gray-700 rounded animate-pulse my-2" />
            ) : queueQuery.isError ? (
              <p className="text-sm text-danger mt-2">{normalizeApiError(queueQuery.error).message}</p>
            ) : (
              <p className="text-3xl font-extrabold text-text dark:text-white mt-1">
                {queueQuery.data?.totalElements ?? 0}
              </p>
            )}
            <p className="text-xs text-text-muted dark:text-gray-400">
              Voter applications awaiting review in scope
            </p>
          </div>
          <Link
            to="/support/pending"
            className="text-sm font-semibold text-primary hover:underline mt-4 inline-block"
          >
            Open Review Queue →
          </Link>
        </div>

        {/* Current Election Cycle */}
        <div className="card dark:bg-surface-raisedDark dark:border-surface-borderDark flex flex-col justify-between">
          <div>
            <span className="text-xs font-bold text-text-muted dark:text-gray-400 uppercase tracking-wider">
              Electoral Cycle
            </span>
            {cyclesQuery.isPending ? (
              <div className="h-9 w-24 bg-gray-200 dark:bg-gray-700 rounded animate-pulse my-2" />
            ) : currentCycle ? (
              <div className="mt-1">
                <div className="flex items-center gap-2">
                  <p className="text-2xl font-bold text-text dark:text-white">
                    {currentCycle.year} Cycle
                  </p>
                  <span
                    className={`text-xs font-semibold px-2 py-0.5 rounded-full ${
                      currentCycle.status === 'ACTIVE'
                        ? 'bg-emerald-100 text-emerald-800 dark:bg-emerald-950 dark:text-emerald-300'
                        : 'bg-amber-100 text-amber-800 dark:bg-amber-950 dark:text-amber-300'
                    }`}
                  >
                    {currentCycle.status}
                  </span>
                </div>
                <p className="text-xs text-text-muted dark:text-gray-400 mt-1">
                  {currentCycle.status === 'ACTIVE'
                    ? `Closes: ${new Date(currentCycle.endDateTime).toLocaleDateString()}`
                    : `Starts: ${new Date(currentCycle.startDateTime).toLocaleDateString()}`}
                </p>
              </div>
            ) : (
              <p className="text-sm text-text-muted dark:text-gray-400 mt-2">
                No election cycle found.
              </p>
            )}
          </div>
          <Link
            to="/results"
            className="text-sm font-semibold text-primary hover:underline mt-4 inline-block"
          >
            Live Results Dashboard →
          </Link>
        </div>

        {/* Scope Status */}
        <div className="card dark:bg-surface-raisedDark dark:border-surface-borderDark flex flex-col justify-between">
          <div>
            <span className="text-xs font-bold text-text-muted dark:text-gray-400 uppercase tracking-wider">
              Authorization Status
            </span>
            <div className="flex items-center gap-2 mt-1">
              <span className="w-2.5 h-2.5 rounded-full bg-emerald-500 animate-pulse"></span>
              <p className="text-xl font-bold text-text dark:text-white">
                Scoped Active
              </p>
            </div>
            <p className="text-xs text-text-muted dark:text-gray-400 mt-1">
              Actions are strictly validated against your assigned zone
            </p>
          </div>
          <Link
            to="/admin/assignments"
            className="text-sm font-semibold text-primary hover:underline mt-4 inline-block"
          >
            View Scope Details →
          </Link>
        </div>
      </div>

      {/* Administrative Operations */}
      <div>
        <h2 className="text-lg font-bold text-text dark:text-white mb-3">
          Administrative Operations
        </h2>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          <div className="card dark:bg-surface-raisedDark dark:border-surface-borderDark p-5 flex flex-col justify-between">
            <div>
              <h3 className="font-bold text-text dark:text-white text-base">Register Candidate</h3>
              <p className="text-xs text-text-muted dark:text-gray-400 mt-1">
                Nominate a candidate for a race in your jurisdiction and upload their photo for approval.
              </p>
            </div>
            <Link
              to="/admin/candidates/register"
              className="text-sm font-semibold text-primary hover:underline mt-4"
            >
              Register Candidate →
            </Link>
          </div>

          <div className="card dark:bg-surface-raisedDark dark:border-surface-borderDark p-5 flex flex-col justify-between">
            <div>
              <h3 className="font-bold text-text dark:text-white text-base">Candidates in Scope</h3>
              <p className="text-xs text-text-muted dark:text-gray-400 mt-1">
                View candidate rosters for races within your designated jurisdiction.
              </p>
            </div>
            <Link
              to="/admin/candidates"
              className="text-sm font-semibold text-primary hover:underline mt-4"
            >
              View Candidates →
            </Link>
          </div>

          <div className="card dark:bg-surface-raisedDark dark:border-surface-borderDark p-5 flex flex-col justify-between">
            <div>
              <h3 className="font-bold text-text dark:text-white text-base">Voter Verification</h3>
              <p className="text-xs text-text-muted dark:text-gray-400 mt-1">
                Review pending applicant identity details and confirm voting eligibility.
              </p>
            </div>
            <Link
              to="/support/pending"
              className="text-sm font-semibold text-primary hover:underline mt-4"
            >
              Open Support Queue →
            </Link>
          </div>
        </div>
      </div>

      <div className="pt-4 border-t border-border dark:border-surface-borderDark text-xs text-text-muted dark:text-gray-400 flex justify-between items-center">
        <span>Support desk: {config.supportEmail}</span>
        <span>Scoped Admin Node</span>
      </div>
    </motion.div>
  );
}
