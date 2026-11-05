import { useState } from 'react';
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom';
import { ThemeToggle } from '../ThemeToggle';
import { Disclaimer } from '../Disclaimer';
import { config } from '../../constants/config';
import { useAuthStore } from '../../store/authStore';

export function PublicLayout() {
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const location = useLocation();
  const isAuthed = useAuthStore((s) => s.isAuthenticated);
  const user = useAuthStore((s) => s.user);

  const navLinks = [
    { label: 'Home', to: '/' },
    { label: 'Live Results', to: '/results' },
    { label: 'Verify Tally', to: '/tally' },
    { label: 'Voter Status', to: '/lookup' },
  ];

  return (
    <div className="min-h-screen flex flex-col bg-background dark:bg-surface-dark text-text dark:text-gray-100 transition-colors duration-200">
      {/* Sticky Glass Navbar */}
      <nav className="sticky top-0 z-50 backdrop-blur-md bg-white/90 dark:bg-surface-dark/90 border-b border-border dark:border-surface-borderDark">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-16 flex items-center justify-between">
          {/* Brand */}
          <Link to="/" className="flex items-center gap-2 no-underline">
            <span className="w-8 h-8 rounded-md bg-primary flex items-center justify-center text-white font-bold text-lg shadow-sm">
              NV
            </span>
            <div className="flex flex-col">
              <span className="font-extrabold text-lg text-primary tracking-tight leading-none">
                NigeriaVote
              </span>
              <span className="text-[10px] uppercase font-semibold text-text-muted dark:text-gray-400 tracking-wider">
                Simulation Demo
              </span>
            </div>
          </Link>

          {/* Desktop Nav Links */}
          <div className="hidden md:flex items-center gap-1">
            {navLinks.map((link) => (
              <NavLink
                key={link.to}
                to={link.to}
                className={({ isActive }) =>
                  `px-3 py-2 rounded-md text-sm font-medium transition-colors ${
                    isActive
                      ? 'text-primary bg-primary-subtle dark:bg-primary-darkSubtle font-semibold'
                      : 'text-text-muted dark:text-gray-300 hover:text-text dark:hover:text-white hover:bg-gray-100 dark:hover:bg-gray-800'
                  }`
                }
              >
                {link.label}
              </NavLink>
            ))}
          </div>

          {/* Right Action Controls */}
          <div className="flex items-center gap-3">
            <ThemeToggle />

            {isAuthed && user ? (
              <Link
                to={
                  user.role === 'SUPER_ADMIN'
                    ? '/super-admin'
                    : user.role === 'ADMIN'
                    ? '/admin'
                    : '/voter/ballot'
                }
                className="hidden sm:inline-flex items-center px-4 py-2 rounded-md bg-primary hover:bg-primary-hover text-white text-sm font-semibold shadow-sm transition-all"
              >
                Go to Dashboard →
              </Link>
            ) : (
              <div className="hidden sm:flex items-center gap-2">
                <Link
                  to="/register"
                  className="px-3 py-2 rounded-md text-sm font-semibold text-primary hover:bg-primary-subtle dark:hover:bg-primary-darkSubtle transition-colors"
                >
                  Register
                </Link>
                <Link
                  to="/login"
                  className="px-4 py-2 rounded-md bg-primary hover:bg-primary-hover text-white text-sm font-semibold shadow-sm transition-all"
                >
                  Sign In
                </Link>
              </div>
            )}

            {/* Mobile Hamburger Button */}
            <button
              type="button"
              onClick={() => setMobileMenuOpen(!mobileMenuOpen)}
              className="md:hidden p-2 rounded-md border border-border dark:border-surface-borderDark text-text dark:text-gray-200"
              aria-label="Toggle navigation menu"
            >
              {mobileMenuOpen ? '✕' : '☰'}
            </button>
          </div>
        </div>

        {/* Mobile Dropdown Drawer */}
        {mobileMenuOpen && (
          <div className="md:hidden border-b border-border dark:border-surface-borderDark bg-surface-raised dark:bg-surface-raisedDark px-4 py-3 space-y-2">
            {navLinks.map((link) => (
              <Link
                key={link.to}
                to={link.to}
                onClick={() => setMobileMenuOpen(false)}
                className={`block px-3 py-2 rounded-md text-base font-medium ${
                  location.pathname === link.to
                    ? 'text-primary bg-primary-subtle dark:bg-primary-darkSubtle font-semibold'
                    : 'text-text dark:text-gray-200 hover:bg-gray-100 dark:hover:bg-gray-800'
                }`}
              >
                {link.label}
              </Link>
            ))}
            <div className="pt-2 border-t border-border dark:border-surface-borderDark flex flex-col gap-2">
              <Link
                to="/register"
                onClick={() => setMobileMenuOpen(false)}
                className="text-center py-2.5 rounded-md border border-primary text-primary font-semibold text-sm"
              >
                Register to Vote
              </Link>
              <Link
                to="/login"
                onClick={() => setMobileMenuOpen(false)}
                className="text-center py-2.5 rounded-md bg-primary text-white font-semibold text-sm"
              >
                Sign In
              </Link>
            </div>
          </div>
        )}
      </nav>

      {/* Main Outlet */}
      <div className="flex-1">
        <Outlet />
      </div>

      {/* Unified Global Footer */}
      <footer className="mt-auto border-t border-border dark:border-surface-borderDark bg-surface dark:bg-surface-raisedDark py-10 transition-colors">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 flex flex-col gap-6">
          <Disclaimer compact />

          <div className="grid grid-cols-1 md:grid-cols-4 gap-8 text-sm">
            <div className="space-y-2">
              <span className="font-extrabold text-primary text-lg">NigeriaVote Demo</span>
              <p className="text-text-muted dark:text-gray-400 text-xs leading-relaxed">
                A learning & portfolio demonstration simulating Nigerian federal, state, and local election structures.
              </p>
            </div>

            <div>
              <h4 className="font-semibold text-text dark:text-gray-200 mb-2">Voter Services</h4>
              <ul className="space-y-1.5 text-xs text-text-muted dark:text-gray-400 list-none p-0">
                <li><Link to="/register" className="hover:text-primary">Apply for Voter ID</Link></li>
                <li><Link to="/lookup" className="hover:text-primary">Voter Registration Status</Link></li>
                <li><Link to="/login" className="hover:text-primary">Sign in to Vote</Link></li>
                <li><Link to="/recovery" className="hover:text-primary">Account Recovery</Link></li>
              </ul>
            </div>

            <div>
              <h4 className="font-semibold text-text dark:text-gray-200 mb-2">Transparency & Audit</h4>
              <ul className="space-y-1.5 text-xs text-text-muted dark:text-gray-400 list-none p-0">
                <li><Link to="/results" className="hover:text-primary">Live STOMP Aggregate Feed</Link></li>
                <li><Link to="/tally" className="hover:text-primary">Tamper-Evident Hash Verifier</Link></li>
              </ul>
            </div>

            <div>
              <h4 className="font-semibold text-text dark:text-gray-200 mb-2">Support & Contact</h4>
              <p className="text-xs text-text-muted dark:text-gray-400 leading-relaxed">
                Project questions or technical inquiries:<br />
                <a href={`mailto:${config.supportEmail}`} className="text-primary font-medium">
                  {config.supportEmail}
                </a>
              </p>
            </div>
          </div>

          <div className="pt-6 border-t border-border dark:border-surface-borderDark text-xs text-text-muted dark:text-gray-500 flex flex-col sm:flex-row justify-between items-center gap-2">
            <span>© {new Date().getFullYear()} Non-Official Election System Simulator. Personal portfolio project.</span>
            <span className="flex items-center gap-1.5">
              <span className="w-2 h-2 rounded-full bg-emerald-500 animate-pulse"></span>
              All systems simulated live
            </span>
          </div>
        </div>
      </footer>
    </div>
  );
}