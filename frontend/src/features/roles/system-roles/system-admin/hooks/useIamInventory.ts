import { useCallback, useEffect, useState } from 'react';
import { iamInventoryApi } from '../api/iam-inventory.api';
import { IamInventoryDetails, IamInventorySnapshotSummary } from '../types/iam-inventory.types';

export function useIamInventory() {
  const [current, setCurrent] = useState<IamInventoryDetails | null>(null);
  const [snapshots, setSnapshots] = useState<IamInventorySnapshotSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const load = useCallback(async () => { setLoading(true); setError(null); try { const [detail, history] = await Promise.all([iamInventoryApi.current(), iamInventoryApi.snapshots()]); setCurrent(detail); setSnapshots(history); } catch (cause) { setError(cause instanceof Error ? cause.message : 'Unable to load IAM inventory'); } finally { setLoading(false); } }, []);
  useEffect(() => { void load(); }, [load]);
  return { current, snapshots, loading, error, refresh: load };
}
