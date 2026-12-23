import type { Metadata } from 'next';
import './globals.css';

export const metadata: Metadata = {
  title: 'LyiriChord Admin — Visual Sync Editor & Audio Pipeline',
  description: 'Indigenous music catalog, visual chord/lyric sync editor, and automated FFmpeg Opus pipeline',
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en" className="dark">
      <body className="min-h-screen bg-[#0D1211] text-slate-100 antialiased">{children}</body>
    </html>
  );
}
