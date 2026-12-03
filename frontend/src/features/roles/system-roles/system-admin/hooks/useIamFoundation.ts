import { useCallback, useEffect, useState } from 'react';
import { iamFoundationApi } from '../api/iam-foundation.api';
import { IamFoundationSummary } from '../types/iam-foundation.types';

export function useIamFoundation() {
  const [summary, setSummary] = useState<IamFoundationSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const load = useCallback(async (verify = false) => { setLoading(true); setError(null); try { setSummary(verify ? await iamFoundationApi.verify() : await iamFoundationApi.getSummary()); } catch (cause) { setError(cause instanceof Error ? cause.message : 'Unable to load IAM foundation status'); } finally { setLoading(false); } }, []);
  useEffect(() => { void load(); }, [load]);
  return { summary, loading, error, refresh: () => load(false), verify: () => load(true) };
}
