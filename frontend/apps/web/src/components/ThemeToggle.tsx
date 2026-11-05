import { motion } from 'framer-motion';
import { useThemeStore } from '../store/themeStore';

export function ThemeToggle({ className = '' }: { className?: string }) {
  const { theme, toggleTheme } = useThemeStore();
  const isDark = theme === 'dark';

  return (
    <button
      type="button"
      onClick={toggleTheme}
      aria-label={`Switch to ${isDark ? 'light' : 'dark'} mode`}
      className={`p-2 rounded-md border border-border dark:border-surface-borderDark bg-surface dark:bg-surface-raisedDark text-text dark:text-gray-200 hover:bg-gray-100 dark:hover:bg-gray-700 transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary ${className}`}
    >
      <motion.div
        key={theme}
        initial={{ rotate: -45, opacity: 0 }}
        animate={{ rotate: 0, opacity: 1 }}
        exit={{ rotate: 45, opacity: 0 }}
        transition={{ duration: 0.2 }}
        className="text-base leading-none flex items-center justify-center w-5 h-5"
      >
        {isDark ? '☀️' : '🌙'}
      </motion.div>
    </button>
  );
}