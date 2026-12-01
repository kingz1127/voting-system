import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import { auditApi } from '../../api/auditApi';
import { electionApi } from '../../api/electionApi';
import { voterApi } from '../../api/voterApi';
import { normalizeApiError } from '../../api/client';
import { Disclaimer } from '../../components/Disclaimer';
import { config } from '../../constants/config';

export function SuperAdminDashboardPage() {
  const reduce = useReducedMotion();
  const [auditPage, setAuditPage] = useState(0);

  const cyclesQuery = useQuery({
    queryKey: ['super', 'cycles'],
    queryFn: () => electionApi.listCycles(),
    staleTime: 30_000,
  });

  const queueQuery = useQuery({
    queryKey: ['super', 'queue-count'],
    queryFn: () => voterApi.listPendingReview(0, 1),
    refetchInterval: 30_000,
  });

  const auditQuery = useQuery({
    queryKey: ['super', 'audit', auditPage],
    queryFn: () => auditApi.list({ page: auditPage, size: 10 }),
    staleTime: 10_000,
  });

  return (
    <motion.div
      initial={reduce ? false : { opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.25 }}
      className="max-w-6xl mx-auto space-y-6"
    >
      <div>
        <div className="inline-flex items-center gap-2 px-2.5 py-0.5 rounded-pill bg-primary-subtle dark:bg-primary-darkSubtle text-primary font-bold text-xs uppercase tracking-wider mb-2">
          Super Admin Control Center
        </div>
        <h1 className="text-3xl font-extrabold text-text dark:text-white tracking-tight">
          System Overview & Operations
        </h1>
      </div>

      <Disclaimer compact />

      {/* Metrics Row */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
        <div className="card dark:bg-surface-raisedDark dark:border-surface-borderDark flex flex-col justify-between">
          <div>
            <span className="text-xs font-bold text-text-muted dark:text-gray-400 uppercase tracking-wider">
              Elections
            </span>
            {cyclesQuery.isPending ? (
              <div className="h-9 w-16 bg-gray-200 dark:bg-gray-700 rounded animate-pulse my-2" />
            ) : cyclesQuery.isError ? (
              <p className="text-sm text-danger mt-2">{normalizeApiError(cyclesQuery.error).message}</p>
            ) : (
              <p className="text-3xl font-extrabold text-text dark:text-white mt-1">
                {cyclesQuery.data && cyclesQuery.data.length > 0 ? cyclesQuery.data.length : '—'}
              </p>
            )}
            <p className="text-xs text-text-muted dark:text-gray-400">
              {cyclesQuery.data?.filter((c) => c.status === 'ACTIVE').length ?? 0} active election cycle
            </p>
          </div>
          <Link to="/super-admin/elections" className="text-sm font-semibold text-primary hover:underline mt-4 inline-block">
            Manage Cycles →
          </Link>
        </div>

        <div className="card dark:bg-surface-raisedDark dark:border-surface-borderDark flex flex-col justify-between">
          <div>
            <span className="text-xs font-bold text-text-muted dark:text-gray-400 uppercase tracking-wider">
              Pending Voter Reviews
            </span>
            {queueQuery.isPending ? (
              <div className="h-9 w-16 bg-gray-200 dark:bg-gray-700 rounded animate-pulse my-2" />
            ) : queueQuery.isError ? (
              <p className="text-sm text-danger mt-2">{normalizeApiError(queueQuery.error).message}</p>
            ) : (
              <p className="text-3xl font-extrabold text-text dark:text-white mt-1">
                {queueQuery.data?.totalElements ? queueQuery.data.totalElements : '—'}
              </p>
            )}
            <p className="text-xs text-text-muted dark:text-gray-400">Applications awaiting identity review</p>
          </div>
          <Link to="/support/pending" className="text-sm font-semibold text-primary hover:underline mt-4 inline-block">
            Open Review Queue →
          </Link>
        </div>

        <div className="card dark:bg-surface-raisedDark dark:border-surface-borderDark flex flex-col justify-between">
          <div>
            <span className="text-xs font-bold text-text-muted dark:text-gray-400 uppercase tracking-wider">
              Voter Turnout
            </span>
            {/* votedCount is not implemented on the backend — never render 0. */}
            <p className="text-3xl font-extrabold text-text-muted dark:text-gray-400 mt-1">
              Not available
            </p>
            <p className="text-xs text-text-muted dark:text-gray-400">
              Live aggregate results — see the results dashboard.
            </p>
          </div>
          <Link to="/results" className="text-sm font-semibold text-primary hover:underline mt-4 inline-block">
            View Live Results →
          </Link>
        </div>
      </div>

      {/* Administrative Modules Grid */}
      <div>
        <h2 className="text-lg font-bold text-text dark:text-white mb-3">
          Administrative Modules
        </h2>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          <ToolCard
            title="Administrator Accounts"
            description="Invite new admins, manage scope assignments (office/jurisdiction), suspend, or reactivate accounts."
            linkTo="/super-admin/admins"
            linkText="Manage Admins →"
          />
          <ToolCard
            title="Election Cycles"
            description="Create upcoming election cycles, monitor active cycles, or force-close elections with justification."
            linkTo="/super-admin/elections"
            linkText="Manage Cycles →"
          />
          <ToolCard
            title="Offices & Jurisdictions"
            description="Configure electoral offices (President, Governor, Senator, Reps, Chairman, Councillor) per cycle."
            linkTo="/super-admin/offices"
            linkText="Manage Offices →"
          />
          <ToolCard
            title="Political Parties"
            description="Register officially recognized political parties, abbreviations, and references."
            linkTo="/super-admin/parties"
            linkText="Manage Parties →"
          />
          <ToolCard
            title="Candidate Approvals"
            description="Review candidate registrations submitted by scoped admins and approve or reject them."
            linkTo="/super-admin/candidates/pending"
            linkText="Candidate Approval Queue →"
          />
          <ToolCard
            title="Voter Identity Queue"
            description="Review pending identity applications and compare submitted details for approval."
            linkTo="/support/pending"
            linkText="Voter Verification Queue →"
          />
        </div>
      </div>

      {/* Audit Trail */}
      <div className="card dark:bg-surface-raisedDark dark:border-surface-borderDark space-y-4">
        <div className="flex justify-between items-baseline">
          <h2 className="text-base font-bold text-text dark:text-white">System Audit Trail</h2>
          <span className="text-xs text-text-muted dark:text-gray-400">Immutable security event log</span>
        </div>

        {auditQuery.isPending ? (
          <div className="h-20 bg-gray-100 dark:bg-gray-800 rounded animate-pulse" />
        ) : auditQuery.isError ? (
          <p className="text-xs text-danger">{normalizeApiError(auditQuery.error).message}</p>
        ) : !Array.isArray(auditQuery.data?.content) || auditQuery.data.content.length === 0 ? (
          <p className="text-xs text-text-muted dark:text-gray-400">No audit events yet.</p>
        ) : (
          <>
            <div className="border border-border dark:border-surface-borderDark rounded-md overflow-hidden divide-y divide-border dark:divide-surface-borderDark text-xs">
              {auditQuery.data.content.map((e) => (
                <div key={e.eventId} className="p-3 grid grid-cols-1 md:grid-cols-3 gap-2 items-center bg-surface-raised dark:bg-surface-raisedDark">
                  <span className="font-mono font-bold text-primary">{e.actionType}</span>
                  <span className="text-text-muted dark:text-gray-300 truncate">
                    {e.actorRole} → {e.targetId?.slice(0, 8)}… {e.reason ? ` · ${e.reason}` : ''}
                  </span>
                  <span className="text-text-muted dark:text-gray-400 text-right md:text-right">
                    {new Date(e.occurredAt).toLocaleString()}
                  </span>
                </div>
              ))}
            </div>

            {(auditQuery.data.totalPages ?? 0) > 1 && (
              <div className="flex justify-between items-center text-xs pt-2">
                <button
                  type="button"
                  onClick={() => setAuditPage((p) => Math.max(0, p - 1))}
                  disabled={auditPage === 0}
                  className="px-3 py-1.5 rounded border border-border dark:border-surface-borderDark disabled:opacity-50"
                >
                  ← Previous
                </button>
                <span className="text-text-muted dark:text-gray-400">
                  Page {auditPage + 1} of {auditQuery.data.totalPages}
                </span>
                <button
                  type="button"
                  onClick={() => setAuditPage((p) => p + 1)}
                  disabled={auditPage >= (auditQuery.data.totalPages ?? 1) - 1}
                  className="px-3 py-1.5 rounded border border-border dark:border-surface-borderDark disabled:opacity-50"
                >
                  Next →
                </button>
              </div>
            )}
          </>
        )}
      </div>

      <div className="text-xs text-text-muted dark:text-gray-400 text-center">
        Support desk: {config.supportEmail}
      </div>
    </motion.div>
  );
}

function ToolCard({ title, description, linkTo, linkText }: { title: string; description: string; linkTo: string; linkText: string }) {
  return (
    <div className="card dark:bg-surface-raisedDark dark:border-surface-borderDark p-5 flex flex-col justify-between">
      <div>
        <h3 className="font-bold text-text dark:text-white text-base">{title}</h3>
        <p className="text-xs text-text-muted dark:text-gray-400 mt-1">{description}</p>
      </div>
      <Link to={linkTo} className="text-sm font-semibold text-primary hover:underline mt-4">
        {linkText}
      </Link>
    </div>
  );
}