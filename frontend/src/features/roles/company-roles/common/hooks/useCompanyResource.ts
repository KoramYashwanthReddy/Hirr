import { useCallback, useEffect, useState } from 'react';
import { CompanyApiError } from '../types/company-common.types';

export interface CompanyResourceState<T> {
  data: T | null;
  loading: boolean;
  error: CompanyApiError | null;
  reload: () => Promise<void>;
}

export function useCompanyResource<T>(
  loader: () => Promise<T>,
  deps: React.DependencyList = []
): CompanyResourceState<T> {
  const [data, setData] = useState<T | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<CompanyApiError | null>(null);

  const reload = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const result = await loader();
      setData(result);
    } catch (err) {
      const apiErr = err as Partial<CompanyApiError>;
      setError({
        status: typeof apiErr?.status === 'number' ? apiErr.status : 500,
        message: apiErr?.message || 'Unable to load workspace data.',
        correlationId: apiErr?.correlationId,
      });
    } finally {
      setLoading(false);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps);

  useEffect(() => {
    void reload();
  }, [reload]);

  return { data, loading, error, reload };
}
