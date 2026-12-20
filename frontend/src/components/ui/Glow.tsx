export function Glow() {
  const fade = 'radial-gradient(ellipse 80% 50% at 50% 0%, #000 10%, transparent 75%)';
  return (
    <div aria-hidden className="pointer-events-none fixed inset-0 -z-10 overflow-hidden">
      <div className="absolute -right-40 -top-40 size-[520px] rounded-full bg-violet/15 blur-3xl motion-safe:animate-drift" />
      <div className="absolute -bottom-52 left-1/4 size-[520px] rounded-full bg-primary/10 blur-3xl [animation-delay:-9s] motion-safe:animate-drift" />
      <div
        className="absolute inset-0 opacity-[0.04]"
        style={{
          backgroundImage:
            'linear-gradient(rgb(var(--text)) 1px, transparent 1px), linear-gradient(90deg, rgb(var(--text)) 1px, transparent 1px)',
          backgroundSize: '56px 56px',
          maskImage: fade,
          WebkitMaskImage: fade,
        }}
      />
    </div>
  );
}