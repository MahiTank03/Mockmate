import { useEffect, useState } from 'react';

export function ScrollProgress() {
  const [progress, setProgress] = useState(0);

  useEffect(() => {
    function onScroll() {
      const page = document.documentElement;
      const max = page.scrollHeight - page.clientHeight;
      setProgress(max > 0 ? Math.min(1, page.scrollTop / max) : 0);
    }
    window.addEventListener('scroll', onScroll, { passive: true });
    return () => window.removeEventListener('scroll', onScroll);
  }, []);

  return (
    <div
      aria-hidden
      className="absolute inset-x-0 bottom-0 h-0.5 origin-left bg-gradient-to-r from-primary to-violet"
      style={{ transform: `scaleX(${progress})` }}
    />
  );
}
