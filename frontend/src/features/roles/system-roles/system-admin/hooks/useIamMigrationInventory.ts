import { useCallback, useEffect, useState } from 'react';
import { loadIamMigrationInventory } from '../api/iam-migration.api';
import type { IamMigrationInventory } from '../types/iam-migration.types';

export function useIamMigrationInventory() {
  const [inventory, setInventory] = useState<IamMigrationInventory | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const refresh = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setInventory(await loadIamMigrationInventory());
    } catch (cause) {
      setInventory(null);
      setError(cause instanceof Error ? cause.message : 'Unable to load IAM migration inventory.');
    } finally {
      setLoading(false);
    }
  }, []);
  useEffect(() => { void refresh(); }, [refresh]);
  return { inventory, loading, error, refresh };
}
