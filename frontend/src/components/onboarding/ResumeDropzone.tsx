import { Upload } from 'lucide-react';
import { useRef, useState } from 'react';
import type { DragEvent } from 'react';
import { MAX_RESUME_MB } from '../../lib/api/resumes';

interface Props {
  onFile: (file: File) => void;
  disabled?: boolean;
}

export function ResumeDropzone({ onFile, disabled = false }: Props) {
  const input = useRef<HTMLInputElement>(null);
  const [dragging, setDragging] = useState(false);

  function pick(files: FileList | null) {
    const file = files?.[0];
    if (file && !disabled) onFile(file);
  }

  function onDrop(e: DragEvent<HTMLDivElement>) {
    e.preventDefault();
    setDragging(false);
    pick(e.dataTransfer.files);
  }

  return (
    <div
      onDragOver={(e) => {
        e.preventDefault();
        if (!disabled) setDragging(true);
      }}
      onDragLeave={() => setDragging(false)}
      onDrop={onDrop}
      className={`rounded-xl border border-dashed px-6 py-12 text-center transition-all duration-200 ${
        dragging
          ? 'scale-[1.01] border-primary bg-primary/10'
          : 'border-primary/40 bg-surface-sunken hover:border-primary/70 hover:bg-primary/5'
      } ${disabled ? 'opacity-60' : ''}`}
    >
      <span className="mx-auto grid size-16 place-items-center rounded-lg bg-primary/15 text-primary">
        <Upload className="size-7" aria-hidden />
      </span>
      <p className="mt-5 text-2xl font-medium tracking-heading">Drop your PDF here</p>
      <p className="mt-2 text-sm text-ink-secondary">PDF only, up to {MAX_RESUME_MB} MB</p>

      <input
        ref={input}
        type="file"
        accept="application/pdf,.pdf"
        aria-label="Resume PDF file"
        disabled={disabled}
        className="sr-only"
        onChange={(e) => {
          pick(e.target.files);
          e.target.value = ''; // lets the same file be chosen again after an error
        }}
      />
      <button
        type="button"
        disabled={disabled}
        onClick={() => input.current?.click()}
        className="mt-6 h-11 rounded-md border border-line-strong bg-surface-raised px-5 font-semibold text-ink transition-colors hover:border-primary disabled:cursor-not-allowed disabled:opacity-60"
      >
        Choose a file
      </button>
    </div>
  );
}