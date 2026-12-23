import type { Config } from 'tailwindcss';

const config: Config = {
  content: ['./src/**/*.{js,ts,jsx,tsx,mdx}'],
  theme: {
    extend: {
      colors: {
        obsidian: '#0D1211',
        slatepine: '#161E1D',
        charcoalteal: '#1E2927',
        emeraldbrand: '#34D399',
        deepteal: '#0F4C4C',
        amberbrand: '#F59E0B',
        coralbrand: '#EF4444',
      },
    },
  },
  plugins: [],
};

export default config;
