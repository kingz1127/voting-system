


import type { Config } from 'tailwindcss';

const config: Config = {
  darkMode: 'class',
  content: [
    './index.html',
    './src/**/*.{ts,tsx}',
  ],
  theme: {
    extend: {
      colors: {
        primary: {
          DEFAULT: '#0F7A3D',
          hover: '#0B5E2E',
          pressed: '#094C25',
          disabled: '#94BFA6',
          subtle: 'var(--color-primary-subtle, #E7F3EC)',
          darkSubtle: '#092F18',
        },
        background: 'var(--color-background, #FFFFFF)',
        surface: {
          DEFAULT: 'var(--color-surface, #F9FAFB)',
          raised: 'var(--color-surface-raised, #FFFFFF)',
          dark: '#111827',
          raisedDark: '#1F2937',
          borderDark: '#374151',
        },
        border: {
          DEFAULT: 'var(--color-border, #E5E7EB)',
          strong: 'var(--color-border-strong, #9CA3AF)',
        },
        text: {
          DEFAULT: 'var(--color-text, #111827)',
          muted: 'var(--color-text-muted, #4B5563)',
          disabled: '#9CA3AF',
          'on-primary': '#FFFFFF',
        },
        danger: {
          DEFAULT: '#B91C1C',
          subtle: 'var(--color-danger-subtle, #FEF2F2)',
        },
        warning: {
          DEFAULT: '#B45309',
          subtle: 'var(--color-warning-subtle, #FFFBEB)',
        },
        success: {
          DEFAULT: '#15803D',
          subtle: 'var(--color-success-subtle, #F0FDF4)',
        },
        info: {
          DEFAULT: '#1D4ED8',
          subtle: 'var(--color-info-subtle, #EFF6FF)',
        },
      },
      fontFamily: {
        sans: ['Inter', 'system-ui', '-apple-system', 'Segoe UI', 'Roboto', 'sans-serif'],
        mono: ['ui-monospace', 'SFMono-Regular', 'Menlo', 'monospace'],
      },
      borderRadius: {
        sm: '6px',
        md: '10px',
        lg: '14px',
        pill: '999px',
      },
    },
  },
  plugins: [],
  safelist: [
    'bg-primary',
    'bg-danger',
    'bg-warning',
    'bg-success',
    'text-text',
    'text-text-muted',
    'text-text-on-primary',
  ],
};

export default config;
