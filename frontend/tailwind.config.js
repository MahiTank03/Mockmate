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
    },
  },
  plugins: [],
};
