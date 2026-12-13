import { Sparkles } from 'lucide-react';

export function Logo() {
  return (
    <div className="flex items-center gap-2.5">
      <span className="grid size-8 place-items-center rounded-sm bg-primary text-primary-on">
        <Sparkles className="size-4" aria-hidden />
      </span>
      <span className="text-xl font-semibold tracking-heading">MockMate</span>
    </div>
  );
}
