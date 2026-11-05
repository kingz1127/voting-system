
import { motion, useReducedMotion } from 'framer-motion';
import { Link } from 'react-router-dom';
import { Disclaimer } from '../../components/Disclaimer';

export function MobileAppNoticePage({ mode }: { mode: 'register' | 'vote' }) {
  const reduce = useReducedMotion();

  const isVote = mode === 'vote';

  return (
    <motion.main
      id="main"
      initial={reduce ? false : { opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.3 }}
      className="max-w-2xl mx-auto px-4 py-12"
    >
      <div className="card-lg dark:bg-surface-raisedDark dark:border-surface-borderDark space-y-6 text-center">
        <div className="w-16 h-16 rounded-full bg-primary-subtle text-primary mx-auto flex items-center justify-center text-3xl">
          📱
        </div>

        <div>
          <span className="text-xs font-bold uppercase tracking-wider text-primary">
            Biometric Hardware Security Protocol
          </span>
          <h1 className="text-2xl sm:text-3xl font-extrabold text-text dark:text-white mt-1">
            {isVote ? 'Voting is Restricted to the Mobile App' : 'Voter Registration is Mobile-Only'}
          </h1>
          <p className="text-sm text-text-muted dark:text-gray-300 mt-2 leading-relaxed">
            To prevent automated bot fraud, impersonation, and coercion, Nigerian electoral security regulations require
            <strong> real-time facial liveness detection</strong> and <strong>hardware biometric authentication</strong>.
            Web browsers cannot securely guarantee these hardware security constraints.
          </p>
        </div>

        <Disclaimer compact />

        <div className="p-4 rounded-lg bg-surface dark:bg-surface-dark border border-border dark:border-surface-borderDark text-left space-y-2.5 text-xs text-text-muted dark:text-gray-300">
          <p className="font-bold text-text dark:text-white uppercase tracking-wider">
            Mandatory Mobile Security Checks:
          </p>
          <div className="flex items-start gap-2">
            <span className="text-emerald-500 font-bold">✓</span>
            <span><strong>3D Facial Liveness:</strong> Interactive human verification (blink/turn challenges) prevents photo replay attacks.</span>
          </div>
          <div className="flex items-start gap-2">
            <span className="text-emerald-500 font-bold">✓</span>
            <span><strong>On-Device Biometrics:</strong> Fingerprint or FaceID validation bound directly to your phone's Secure Enclave.</span>
          </div>
          <div className="flex items-start gap-2">
            <span className="text-emerald-500 font-bold">✓</span>
            <span><strong>Single-Device Lock:</strong> Prevents concurrent sign-ins or multi-browser voting sessions.</span>
          </div>
        </div>

        <div className="pt-2 flex flex-col sm:flex-row gap-3 justify-center">
          <a
            href="https://github.com"
            target="_blank"
            rel="noopener noreferrer"
            className="btn-primary"
          >
            Download Mobile App (.apk / iOS) →
          </a>
          <Link to="/results" className="btn-secondary">
            View Live Results
          </Link>
          <Link to="/lookup" className="btn-secondary">
            Check Voter Status
          </Link>
        </div>
      </div>
    </motion.main>
  );
}
