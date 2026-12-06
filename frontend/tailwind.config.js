/** @type {import('tailwindcss').Config} */

// Warm, ink-tinted greys. They replace Tailwind's cool `slate` so every existing `slate-*` class picks up the
// paper-and-ink palette. Text shades keep WCAG AA contrast on white and on paper (checked: 500 = 5.5:1 on white).
const warmGrey = {
  50: '#faf8f3',
  100: '#f3efe6',
  200: '#e6dfd0',
  300: '#d3cbb9',
  400: '#9a978b',
  500: '#666a60',
  600: '#4d534d',
  700: '#363f3b',
  800: '#222b28',
  900: '#14211e',
  950: '#0b1311'
};

export default {
  content: ['./index.html', './src/**/*.{js,jsx}'],
  theme: {
    extend: {
      fontFamily: {
        // Fraunces has no Devanagari, so Hindi and Marathi headings fall through to Mukta automatically.
        display: ['Fraunces', 'Mukta', 'Georgia', 'serif'],
        body: ['Mukta', 'system-ui', 'sans-serif'],
        sans: ['Mukta', 'system-ui', '-apple-system', 'Segoe UI', 'sans-serif']
      },
      fontSize: {
        // Mukta runs small; nudge the two smallest steps up for legibility.
        xs: ['0.78rem', { lineHeight: '1.15rem' }],
        sm: ['0.9rem', { lineHeight: '1.35rem' }]
      },
      colors: {
        slate: warmGrey,
        ink: { 900: '#14211e', 700: '#33433f', 500: '#5d6b67' },
        paper: { DEFAULT: '#fbf8f1', raised: '#ffffff', sunken: '#f4efe4' },
        line: { DEFAULT: '#e6dfd0', strong: '#d3cbb9' },
        turmeric: { 50: '#fdf6e3', 100: '#f9e8b8', 400: '#e0a526', 600: '#a8770f', 800: '#6b4b08' },
        brand: {
          50: '#edf8f4',
          100: '#d5efe6',
          200: '#aee0cf',
          300: '#7acbb3',
          400: '#43ad91',
          500: '#238d75',
          600: '#176f5d',
          700: '#125a4d',
          800: '#0f493f',
          900: '#0b352f',
          950: '#072420'
        },
        earth: {
          50: '#fff7ed',
          100: '#ffedd5',
          200: '#fed7aa',
          300: '#fdba74',
          400: '#fb923c',
          500: '#ea7a1f',
          // 600 retuned from #c75f13 (4.1:1 on white) to pass AA for small text.
          600: '#a84f10',
          700: '#8a410d'
        },
        field: {
          50: '#f1f8e9',
          100: '#dceec8',
          200: '#b9dc99',
          500: '#639341',
          700: '#385a2d'
        },
        success: { 50: '#ecf7ef', 600: '#1f7a3f', 700: '#17602f' },
        warning: { 50: '#fdf6e3', 600: '#a8770f', 700: '#7d5806' },
        danger: { 50: '#fdf0ef', 600: '#b42318', 700: '#912018' },
        info: { 50: '#eef5fb', 600: '#1f5f99', 700: '#184a78' }
      },
      gridTemplateColumns: {
        14: 'repeat(14, minmax(0, 1fr))'
      },
      borderRadius: {
        lg: '10px',
        panel: '16px'
      },
      boxShadow: {
        // Surfaces rely on borders and tonal fills; shadows are kept for floating layers.
        card: '0 1px 0 rgba(20, 33, 30, 0.04)',
        soft: '0 18px 40px -12px rgba(20, 33, 30, 0.22)',
        lift: '0 8px 24px -10px rgba(20, 33, 30, 0.18)'
      },
      transitionTimingFunction: {
        out: 'cubic-bezier(0.22, 1, 0.36, 1)'
      },
      keyframes: {
        'fade-up': { from: { opacity: '0', transform: 'translateY(6px)' }, to: { opacity: '1', transform: 'none' } },
        'fade-in': { from: { opacity: '0' }, to: { opacity: '1' } },
        shimmer: { '100%': { transform: 'translateX(100%)' } },
        'toast-in': { from: { opacity: '0', transform: 'translateY(8px) scale(0.98)' }, to: { opacity: '1', transform: 'none' } }
      },
      animation: {
        'fade-up': 'fade-up 220ms cubic-bezier(0.22, 1, 0.36, 1) both',
        'fade-in': 'fade-in 180ms ease-out both',
        'toast-in': 'toast-in 200ms cubic-bezier(0.22, 1, 0.36, 1) both'
      }
    }
  },
  plugins: []
};
