import { adminFetch, ensureAdminAuthHeaders } from './system-admin.api';
import { SecurityGate } from '../types/security-readiness.types';

export async function getPhase01SecurityGate(): Promise<SecurityGate> { const response = await adminFetch('/api/v1/support/security-readiness/phase-01', await ensureAdminAuthHeaders()); if (!response) throw new Error('Security readiness request failed'); const body = await response.json(); if (!response.ok || body?.success === false) throw new Error(body?.message || 'Security readiness request failed'); return body.data as SecurityGate; }
