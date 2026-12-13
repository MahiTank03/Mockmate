const base =
  'group relative inline-flex items-center justify-center overflow-hidden rounded-sm font-semibold ' +
  'transition-all duration-200 hover:-translate-y-0.5 active:translate-y-0 ' +
  'before:absolute before:inset-y-0 before:left-0 before:w-1/4 before:-translate-x-full before:skew-x-[-20deg] ' +
  'hover:before:animate-shine';

export const primaryLink = `${base} h-12 gap-2.5 bg-primary px-6 text-base text-primary-on before:bg-white/30 hover:bg-primary-hover hover:shadow-glow active:bg-primary-pressed`;

export const secondaryLink = `${base} h-12 gap-2.5 border border-line-strong bg-surface px-6 text-base text-ink before:bg-primary/10 hover:border-primary/50 hover:bg-surface-raised`;

export const smallPrimaryLink = `${base} h-10 bg-primary px-4 text-[15px] text-primary-on before:bg-white/30 hover:bg-primary-hover hover:shadow-glow active:bg-primary-pressed`;

/** Arrow icon that slides right when the button is hovered. */
export const arrowSlide = 'size-4 transition-transform duration-200 group-hover:translate-x-1';

export type ClaimState = 'supported' | 'vague' | 'contradicted' | 'untested';

/** Border and background for a claim row, matching the claim badge colours. */
export const claimCardTone: Record<ClaimState, string> = {
  supported: 'border-success/40 bg-success/5',
  vague: 'border-warning/40 bg-warning/5',
  contradicted: 'border-danger/40 bg-danger/5',
  untested: 'border-dashed border-line-strong',
};