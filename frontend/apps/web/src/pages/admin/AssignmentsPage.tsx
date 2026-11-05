import { Link } from 'react-router-dom';
import { motion, useReducedMotion } from 'framer-motion';
import { useAuthStore } from '../../store/authStore';
import { Disclaimer } from '../../components/Disclaimer';
import { config } from '../../constants/config';

export function AssignmentsPage() {
  const reduce = useReducedMotion();
  const user = useAuthStore((s) => s.user);

  if (!user) {
    return (
      <div className="p-6 text-center">
        <h1 className="text-xl font-bold">Not signed in</h1>
        <Link to="/admin/login" className="text-primary font-semibold mt-2 inline-block">
          Sign in
        </Link>
      </div>
    );
  }

  return (
    <motion.div
      initial={reduce ? false : { opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.25 }}
      className="max-w-3xl mx-auto space-y-6"
    >
      <header>
        <p className="text-xs uppercase font-bold text-primary tracking-wider">
          Admin · Scope Status
        </p>
        <h1 className="text-3xl font-extrabold text-text dark:text-white tracking-tight mt-1">
          Electoral Scope Authorization
        </h1>
        <p className="text-sm text-text-muted dark:text-gray-400 mt-1">
          Your account is authorized to act on candidate registrations and voter reviews within your assigned scope.
        </p>
      </header>

      <Disclaimer compact />

      <div className="p-6 rounded-lg border border-border dark:border-surface-borderDark bg-white dark:bg-surface-raisedDark shadow-sm space-y-3">
        <div className="flex items-center gap-2">
          <span className="w-2.5 h-2.5 rounded-full bg-emerald-500 animate-pulse"></span>
          <h2 className="text-base font-bold text-text dark:text-white">
            Scoped Access Active
          </h2>
        </div>
        <p className="text-sm text-text-muted dark:text-gray-300 leading-relaxed">
          Your account was configured by a Super Administrator. The security gateway checks your authorization whenever you submit an action:
        </p>
        
        <div className="p-4 rounded-md bg-surface dark:bg-surface-dark border border-border dark:border-surface-borderDark text-xs text-text-muted dark:text-gray-400 space-y-2">
          <p className="font-semibold text-text dark:text-gray-200">Enforcement Rules:</p>
          <ul className="list-disc pl-5 space-y-1">
            <li>
              <strong>Candidate Registration:</strong> The office you select must match the office or state jurisdiction assigned to your account. Selecting an unauthorized race will be rejected with <code>409 Conflict</code>.
            </li>
            <li>
              <strong>Voter Applications:</strong> The voter queue only displays applicants registered within your assigned state or LGA.
            </li>
          </ul>
        </div>

        <div className="pt-2 flex gap-3">
          <Link to="/admin/candidates/register" className="btn-primary text-xs">
            Register Candidate in Scope →
          </Link>
          <Link to="/support/pending" className="btn-secondary text-xs">
            Review Voters in Scope →
          </Link>
        </div>
      </div>

      <footer className="pt-4 border-t border-border dark:border-surface-borderDark flex justify-between items-center text-xs text-text-muted dark:text-gray-400">
        <Link to="/admin" className="text-primary font-semibold hover:underline">
          ← Back to dashboard
        </Link>
        <span>Support: {config.supportEmail}</span>
      </footer>
    </motion.div>
  );
}