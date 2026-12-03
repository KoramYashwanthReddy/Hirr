import { useCallback, useEffect, useState } from 'react';
import { verificationFoundationApi } from '../api/verification-foundation.api';
import { VerificationRun, VerificationSummary } from '../types/verification-foundation.types';

export function useVerificationFoundation() {
  const [summary, setSummary] = useState<VerificationSummary | null>(null);
  const [history, setHistory] = useState<VerificationRun[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const load = useCallback(async () => { setLoading(true); setError(null); try { const [nextSummary, nextHistory] = await Promise.all([verificationFoundationApi.summary(), verificationFoundationApi.history()]); setSummary(nextSummary); setHistory(nextHistory); } catch (cause) { setError(cause instanceof Error ? cause.message : 'Unable to load verification status'); } finally { setLoading(false); } }, []);
  const assess = useCallback(async () => { setLoading(true); setError(null); try { await verificationFoundationApi.assess(); await load(); } catch (cause) { setError(cause instanceof Error ? cause.message : 'Unable to assess verification environment'); setLoading(false); } }, [load]);
  useEffect(() => { void load(); }, [load]);
  return { summary, history, loading, error, refresh: load, assess };
}
