import type { ReactNode } from 'react';
import { useInView } from '../../hooks/useInView';

interface Props {
  children: ReactNode;
  /** Wait this many milliseconds before showing (use it to stagger a row of cards). */
  delay?: number;
  className?: string;
}

export function Reveal({ children, delay = 0, className = '' }: Props) {
  const { ref, inView } = useInView<HTMLDivElement>();
  return (
    <div
      ref={ref}
      style={{ transitionDelay: inView ? `${delay}ms` : '0ms' }}
      className={`motion-safe:transition-all motion-safe:duration-700 motion-safe:ease-out ${
        inView ? '' : 'motion-safe:translate-y-6 motion-safe:opacity-0'
      } ${className}`}
    >
      {children}
    </div>
  );
}