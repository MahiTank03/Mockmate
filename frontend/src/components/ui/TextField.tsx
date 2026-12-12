import { AlertCircle, AlertTriangle } from 'lucide-react';
import type { InputHTMLAttributes, ReactNode } from 'react';

interface Props extends InputHTMLAttributes<HTMLInputElement> {
  id: string;
  label: string;
  icon?: ReactNode;
  trailing?: ReactNode;
  helper?: string;
  error?: string | null;
}

/** Label above, icon inside, error or helper text below. Matches the signup mockup. */
export function TextField({ id, label, icon, trailing, helper, error, className = '', ...input }: Props) {
  const describedBy = error ? `${id}-error` : helper ? `${id}-helper` : undefined;
  return (
    <div className={className}>
      <label htmlFor={id} className="mb-2 block text-sm font-medium text-ink">
        {label}
      </label>
      <div
        className={`flex h-12 items-center gap-3 rounded-md border bg-surface-raised px-4 transition-colors
          focus-within:border-primary ${error ? 'border-danger shadow-[0_0_0_3px_rgb(var(--danger)/0.15)]' : 'border-line-strong'}`}
      >
        {icon && <span className="text-ink-muted" aria-hidden>{icon}</span>}
        <input
          id={id}
          {...input}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy}
                    className="h-full min-w-0 flex-1 bg-transparent text-[15px] text-ink outline-none focus-visible:shadow-none"
        />
        {error && <AlertTriangle className="size-4 text-danger" aria-hidden />}
        {trailing}
      </div>
      {error ? (
        <p id={`${id}-error`} className="mt-2 flex items-center gap-1.5 text-sm text-danger">
          <AlertCircle className="size-4 shrink-0" aria-hidden />
          {error}
        </p>
      ) : helper ? (
        <p id={`${id}-helper`} className="mt-2 text-sm text-ink-secondary">{helper}</p>
      ) : null}
    </div>
  );
}