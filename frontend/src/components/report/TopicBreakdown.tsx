import type { ReportTopic } from '../../lib/api/report';

export function TopicBreakdown({ topics, title = 'Topic breakdown' }: { topics: ReportTopic[]; title?: string }) {
  return (
    <section aria-labelledby="topics-heading" className="rounded-2xl border border-line bg-surface p-6">
      <h2 id="topics-heading" className="text-xl font-medium">
        {title}
      </h2>
      {topics.length === 0 ? (
        <p className="mt-4 text-sm text-ink-secondary">No reviewed answers yet.</p>
      ) : (
        <ul className="mt-5 space-y-4">
          {topics.map((t) => (
            <li key={t.name} className="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-x-4 gap-y-2 sm:grid-cols-[140px_minmax(0,1fr)_40px]">
              <span className="truncate text-sm">{t.name}</span>
              {t.average === null ? (
                <span className="justify-self-start rounded-full border border-line-strong bg-surface-raised px-2.5 py-0.5 text-xs text-ink-secondary sm:col-span-2">
                  Not enough data · {t.answers} {t.answers === 1 ? 'answer' : 'answers'}
                </span>
              ) : (
                <>
                  <span className="order-last col-span-2 sm:order-none sm:col-span-1">
                    <span
                      role="meter"
                      aria-label={t.name}
                      aria-valuemin={0}
                      aria-valuemax={10}
                      aria-valuenow={t.average}
                      className="block h-2 overflow-hidden rounded-full bg-line"
                    >
                      <span className="block h-full rounded-full bg-primary" style={{ width: `${(t.average / 10) * 100}%` }} />
                    </span>
                  </span>
                  <span className="text-right font-mono text-sm text-ink-secondary">{t.average.toFixed(1)}</span>
                </>
              )}
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}