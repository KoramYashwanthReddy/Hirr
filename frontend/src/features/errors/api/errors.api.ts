import { ClientErrorReport } from '../types/errors.types';

export const reportClientError = async (report: ClientErrorReport): Promise<boolean> => {
  try {
    const payload = {
      ...report,
      timestamp: report.timestamp || new Date().toISOString(),
      userAgent: typeof navigator !== 'undefined' ? navigator.userAgent : 'unknown',
    };

    if (typeof navigator !== 'undefined' && navigator.sendBeacon) {
      const blob = new Blob([JSON.stringify(payload)], { type: 'application/json' });
      return navigator.sendBeacon('/api/v1/telemetry/errors', blob);
    }

    const res = await fetch('/api/v1/telemetry/errors', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
      keepalive: true,
    });
    return res.ok;
  } catch {
    // Suppress secondary reporting errors in client boundary
    return false;
  }
};

export const checkSystemHealth = async (): Promise<boolean> => {
  try {
    const res = await fetch('/actuator/health');
    return res.ok;
  } catch {
    return false;
  }
};
