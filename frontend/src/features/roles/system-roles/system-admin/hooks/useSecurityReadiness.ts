import { useCallback, useEffect, useState } from 'react';
import { getPhase01SecurityGate } from '../api/security-readiness.api';
import { SecurityGate } from '../types/security-readiness.types';

export function useSecurityReadiness() { const [gate, setGate] = useState<SecurityGate | null>(null); const [loading, setLoading] = useState(true); const [error, setError] = useState<string | null>(null); const load = useCallback(async () => { setLoading(true); setError(null); try { setGate(await getPhase01SecurityGate()); } catch (cause) { setError(cause instanceof Error ? cause.message : 'Unable to load security readiness'); } finally { setLoading(false); } }, []); useEffect(() => { void load(); }, [load]); return { gate, loading, error, refresh: load }; }
