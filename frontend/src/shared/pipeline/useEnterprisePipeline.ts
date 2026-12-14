import { useState, useEffect, useCallback } from 'react';
import { enterprisePipelineApi } from './enterprise-pipeline.api';
import type { EnterprisePipelineBoard } from './pipeline.types';

export const useEnterprisePipeline = (initialDomain?: string, initialJobId?: number) => {
  const [board, setBoard] = useState<EnterprisePipelineBoard | null>(null);
  const [domain, setDomain] = useState<string>(initialDomain || '');
  const [jobId, setJobId] = useState<number | undefined>(initialJobId);
  const [search, setSearch] = useState('');
  const [priority, setPriority] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [transitioningId, setTransitioningId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  useEffect(() => {
    setJobId(initialJobId);
  }, [initialJobId]);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await enterprisePipelineApi.getBoard({
        domain: domain || undefined,
        jobId,
        search: search.trim() || undefined,
        priority,
      });
      setBoard(res);
      if (!domain && res.domainKey) setDomain(res.domainKey);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Failed to load pipeline board.');
    } finally {
      setLoading(false);
    }
  }, [domain, jobId, search, priority]);

  useEffect(() => { void load(); }, [load]);

  const moveCard = async (itemId: number, targetStage: string, notes?: string) => {
    if (!board) return false;
    setTransitioningId(itemId);
    setError(null);
    setNotice(null);
    try {
      await enterprisePipelineApi.transition({
        domainKey: board.domainKey,
        itemId,
        targetStage,
        notes,
      });
      setNotice(`Moved item #${itemId} to ${targetStage.replace(/_/g, ' ')}.`);
      await load();
      return true;
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : 'Stage transition failed.');
      return false;
    } finally {
      setTransitioningId(null);
    }
  };

  return {
    board, domain, setDomain, jobId, setJobId, search, setSearch, priority, setPriority,
    loading, transitioningId, error, notice, clearNotice: () => setNotice(null),
    refresh: load, moveCard,
  };
};
