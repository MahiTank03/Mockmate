/** Every colour comes from a CSS variable in src/styles/tokens.css. */
const v = (name) => `rgb(var(--${name}) / <alpha-value>)`;

/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        bg: v('bg'),
        surface: { DEFAULT: v('surface'), raised: v('surface-raised'), sunken: v('surface-sunken') },
        line: { DEFAULT: v('border'), strong: v('border-strong') },
        ink: { DEFAULT: v('text'), secondary: v('text-secondary'), muted: v('muted') },
        primary: { DEFAULT: v('primary'), hover: v('primary-hover'), pressed: v('primary-pressed'), on: v('on-primary') },
        violet: v('violet'),
        success: v('success'),
        warning: v('warning'),
        danger: v('danger'),
        neutral: v('neutral'),
      },
      fontFamily: {
        sans: ['"Inter Variable"', 'ui-sans-serif', 'system-ui', 'sans-serif'],
        mono: ['"JetBrains Mono"', 'ui-monospace', 'SFMono-Regular', 'Menlo', 'monospace'],
      },
      borderRadius: { sm: '8px', md: '12px', lg: '16px', xl: '20px' },
      letterSpacing: { display: '-0.045em', heading: '-0.025em' },
      boxShadow: {
        focus: '0 0 0 3px rgb(var(--primary) / 0.45)',
        glow: '0 0 0 1px rgb(var(--primary) / 0.35), 0 8px 30px -12px rgb(var(--primary) / 0.35)',
      },
      maxWidth: { content: '1200px', reading: '760px' },
      keyframes: {
        'fade-up': {
          '0%': { opacity: '0', transform: 'translateY(18px)' },
          '100%': { opacity: '1', transform: 'translateY(0)' },
        },
        'fade-in': {
          '0%': { opacity: '0' },
          '100%': { opacity: '1' },
        },
        draw: {
          '0%': { strokeDashoffset: '1' },
          '100%': { strokeDashoffset: '0' },
        },
        reveal: {
          '0%': { maxHeight: '0px', opacity: '0' },
          '100%': { maxHeight: '240px', opacity: '1' },
        },
        rise: {
          '0%': { transform: 'translateY(14px)' },
          '100%': { transform: 'translateY(0)' },
        },
        float: {
          '0%, 100%': { transform: 'translateY(0)' },
          '50%': { transform: 'translateY(-8px)' },
        },
        drift: {
          '0%, 100%': { transform: 'translate3d(0, 0, 0) scale(1)' },
          '50%': { transform: 'translate3d(48px, -36px, 0) scale(1.12)' },
        },
        scan: {
          '0%': { top: '0%', opacity: '0' },
          '12%': { opacity: '1' },
          '88%': { opacity: '1' },
          '100%': { top: '100%', opacity: '0' },
        },
        gradient: {
          '0%, 100%': { backgroundPosition: '0% 50%' },
          '50%': { backgroundPosition: '100% 50%' },
        },
        shine: {
          '0%': { transform: 'translateX(-150%) skewX(-20deg)' },
          '100%': { transform: 'translateX(450%) skewX(-20deg)' },
        },
      },
      animation: {
        // "backwards" = hidden during the delay, then the normal styles take over (so hover still works)
        'fade-up': 'fade-up 0.8s cubic-bezier(0.2, 0.8, 0.2, 1) backwards',
        'fade-in': 'fade-in 0.6s ease-out backwards',
        rise: 'rise 0.6s cubic-bezier(0.2, 0.8, 0.2, 1) backwards',
        reveal: 'reveal 0.5s ease-out backwards',
        draw: 'draw 1.4s cubic-bezier(0.2, 0.8, 0.2, 1) 0.3s backwards',
        float: 'float 6s ease-in-out infinite',
        drift: 'drift 18s ease-in-out infinite',
        scan: 'scan 4.5s ease-in-out infinite',
        gradient: 'gradient 8s ease infinite',
        shine: 'shine 0.9s ease-out',
      },
    },
  },
  plugins: [],
};