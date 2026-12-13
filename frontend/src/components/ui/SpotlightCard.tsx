import { useRef } from 'react';
import type { HTMLAttributes, MouseEvent } from 'react';

export function SpotlightCard({ children, className = '', ...rest }: HTMLAttributes<HTMLDivElement>) {
  const ref = useRef<HTMLDivElement>(null);

  function onMove(e: MouseEvent<HTMLDivElement>) {
    const el = ref.current;
    if (!el) return;
    const box = el.getBoundingClientRect();
    el.style.setProperty('--mx', `${e.clientX - box.left}px`);
    el.style.setProperty('--my', `${e.clientY - box.top}px`);
  }

  return (
    <div
      {...rest}
      ref={ref}
      onMouseMove={onMove}
      className={`group relative isolate overflow-hidden transition-all duration-300 hover:-translate-y-1 hover:shadow-glow ${className}`}
    >
      <span
        aria-hidden
        className="pointer-events-none absolute inset-0 -z-10 opacity-0 transition-opacity duration-300 group-hover:opacity-100"
        style={{
          background:
            'radial-gradient(320px circle at var(--mx, 50%) var(--my, 50%), rgb(var(--primary) / 0.14), transparent 60%)',
        }}
      />
      {children}
    </div>
  );
}