import { useCallback, useEffect, useState } from 'react';
import { iamContractsApi } from '../api/iam-contracts.api';
import { ContractCatalog, ContractVocabulary } from '../types/iam-contracts.types';

export function useIamContracts() {
  const [catalog, setCatalog] = useState<ContractCatalog | null>(null);
  const [vocabulary, setVocabulary] = useState<ContractVocabulary | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const load = useCallback(async () => { setLoading(true); setError(null); try { const [nextCatalog, nextVocabulary] = await Promise.all([iamContractsApi.catalog(), iamContractsApi.vocabulary()]); setCatalog(nextCatalog); setVocabulary(nextVocabulary); } catch (cause) { setError(cause instanceof Error ? cause.message : 'Unable to load IAM contracts'); } finally { setLoading(false); } }, []);
  useEffect(() => { void load(); }, [load]);
  return { catalog, vocabulary, loading, error, refresh: load };
}
