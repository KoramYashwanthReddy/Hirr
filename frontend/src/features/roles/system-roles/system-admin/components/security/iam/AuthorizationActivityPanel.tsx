import { useEffect, useState } from 'react';
import { accessRiskApi } from '../../../api/access-risk.api';
import type { AuthorizationActivity } from '../../../types/authorization-activity.types';

interface Props { companyId?: number }

const utcDate = (offsetDays: number): string => {
  const date = new Date();
  date.setUTCDate(date.getUTCDate() + offsetDays);
  return date.toISOString().slice(0, 10);
};

export function AuthorizationActivityPanel({ companyId }: Props) {
  const [fromDate, setFromDate] = useState(() => utcDate(-7));
  const [toDate, setToDate] = useState(() => utcDate(0));
  const [reloadKey, setReloadKey] = useState(0);
  const [activity, setActivity] = useState<AuthorizationActivity | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    const fromTime = new Date(`${fromDate}T00:00:00.000Z`);
    const toTime = new Date(`${toDate}T00:00:00.000Z`);
    toTime.setUTCDate(toTime.getUTCDate() + 1);
    if (!Number.isFinite(fromTime.getTime()) || !Number.isFinite(toTime.getTime())
      || !(fromTime < toTime) || toTime.getTime() - fromTime.getTime() > 90 * 86400000) {
      setError('Select a range of 1 to 90 days.');
      setActivity(null);
      setLoading(false);
      return () => controller.abort();
    }
    setLoading(true);
    setError(null);
    accessRiskApi.getAuthorizationActivity(
      { companyId, fromTime: fromTime.toISOString(), toTime: toTime.toISOString() },
      controller.signal,
    ).then(setActivity).catch((cause: unknown) => {
      if (!controller.signal.aborted) {
        setActivity(null);
        setError(cause instanceof Error ? cause.message : 'Authorization activity could not be loaded.');
      }
    }).finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [companyId, fromDate, toDate, reloadKey]);

  const maxDaily = Math.max(1, ...(activity?.daily.map((day) => day.allowed + day.denied + day.other) ?? []));
  return (
    <section aria-labelledby="authorization-activity-heading" className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h3 id="authorization-activity-heading" className="font-semibold text-slate-900 dark:text-white">Recorded authorization activity</h3>
          <p className="text-xs text-slate-500 dark:text-slate-400">Counts from Module 61 audit events. Decision telemetry coverage is incomplete.</p>
        </div>
        <div className="flex flex-wrap items-end gap-2 text-xs">
          <label className="grid gap-1">From (UTC)<input type="date" value={fromDate} onChange={(event) => setFromDate(event.target.value)} className="rounded border border-slate-300 p-1 dark:border-slate-700 dark:bg-slate-950" /></label>
          <label className="grid gap-1">Through (UTC)<input type="date" value={toDate} onChange={(event) => setToDate(event.target.value)} className="rounded border border-slate-300 p-1 dark:border-slate-700 dark:bg-slate-950" /></label>
          <button type="button" onClick={() => setReloadKey((key) => key + 1)} className="rounded border border-slate-300 px-3 py-1.5 dark:border-slate-700">Refresh</button>
        </div>
      </div>
      {loading && <p role="status" className="mt-4 text-sm">Loading recorded activity…</p>}
      {error && <p role="alert" className="mt-4 text-sm text-rose-700 dark:text-rose-300">{error}</p>}
      {!loading && !error && activity?.coverageStatus === 'INSUFFICIENT_DATA' && (
        <p className="mt-4 text-sm text-amber-700 dark:text-amber-300">No authorization audit events were recorded in this range. This does not establish that no authorization requests occurred.</p>
      )}
      {!loading && !error && activity && activity.recordedAuthorizationEvents > 0 && (
        <>
          <div className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-4">
            {([['Recorded', activity.recordedAuthorizationEvents], ['Allowed', activity.allowed], ['Denied', activity.denied], ['Other', activity.other]] as const).map(([label, value]) => (
              <div key={label} className="rounded-lg border border-slate-200 p-3 dark:border-slate-700"><p className="text-xs text-slate-500 dark:text-slate-400">{label}</p><p className="text-xl font-semibold">{value}</p></div>
            ))}
          </div>
          <p className="mt-3 text-xs text-slate-500 dark:text-slate-400">Latest recorded: {activity.latestRecordedAt ? new Date(activity.latestRecordedAt).toLocaleString() : 'unknown'} · Coverage: audit events only</p>
          <div className="mt-4 space-y-2" aria-label="Daily recorded authorization activity">
            {activity.daily.map((day) => {
              const total = day.allowed + day.denied + day.other;
              return <div key={day.day} className="grid grid-cols-[6rem_1fr_3rem] items-center gap-2 text-xs"><span>{day.day}</span><div className="h-3 rounded bg-slate-100 dark:bg-slate-800"><div className="h-3 rounded bg-blue-600" style={{ width: `${100 * total / maxDaily}%` }} /></div><span className="text-right">{total}</span></div>;
            })}
          </div>
          <div className="mt-4 text-xs"><h4 className="font-semibold">Top source components</h4><ul className="mt-1 space-y-1">{activity.sources.map((source) => <li key={source.sourceComponent}>{source.sourceComponent}: {source.count}</li>)}</ul></div>
        </>
      )}
    </section>
  );
}
