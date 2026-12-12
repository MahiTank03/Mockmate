interface Option {
  value: string;
  label: string;
}

interface Props {
  legend: string;
  name: string;
  value: string;
  options: Option[];
  onChange: (value: string) => void;
  helper?: string;
  className?: string;
}

export function Segmented({ legend, name, value, options, onChange, helper, className = '' }: Props) {
  return (
    <fieldset className={className}>
      <legend className="mb-2 block text-sm font-medium text-ink">{legend}</legend>
      <div className="flex gap-1 rounded-md border border-line-strong bg-surface-raised p-1">
        {options.map((o) => (
          <label key={o.value} className="relative flex-1 cursor-pointer">
            <input
              type="radio"
              name={name}
              value={o.value}
              checked={value === o.value}
              onChange={() => onChange(o.value)}
              className="peer sr-only"
            />
            <span
              className="flex h-11 items-center justify-center rounded-sm px-3 text-sm font-semibold text-ink-secondary
                transition-colors hover:text-ink peer-checked:bg-primary peer-checked:text-primary-on
                peer-focus-visible:ring-2 peer-focus-visible:ring-primary"
            >
              {o.label}
            </span>
          </label>
        ))}
      </div>
      {helper && <p className="mt-2 text-sm text-ink-secondary">{helper}</p>}
    </fieldset>
  );
}