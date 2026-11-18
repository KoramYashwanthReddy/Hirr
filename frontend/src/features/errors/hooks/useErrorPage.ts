import { useEffect, useState } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { ErrorConfig } from '../types/errors.types';
import { ERROR_CONFIGS } from '../data/errors.data';

interface UseErrorPageOptions {
  config?: ErrorConfig;
  defaultStatus?: number;
  autoCountdownSeconds?: number;
}

export const useErrorPage = (options: UseErrorPageOptions = {}) => {
  const navigate = useNavigate();
  const location = useLocation();
  const [countdown, setCountdown] = useState<number | null>(
    options.autoCountdownSeconds || null
  );

  const queryParams = new URLSearchParams(location.search);
  const statusParam = queryParams.get('status') || queryParams.get('code');
  const customMessage = queryParams.get('message');

  const resolvedStatus = statusParam
    ? parseInt(statusParam, 10)
    : options.defaultStatus || 404;

  const baseConfig: ErrorConfig =
    options.config ||
    (ERROR_CONFIGS[resolvedStatus as keyof typeof ERROR_CONFIGS] ?? ERROR_CONFIGS.default);

  const activeConfig: ErrorConfig = customMessage
    ? { ...baseConfig, description: customMessage }
    : baseConfig;

  useEffect(() => {
    const prevTitle = document.title;
    document.title = `${activeConfig.statusCode} - ${activeConfig.title} — Hirr`;
    return () => {
      document.title = prevTitle;
    };
  }, [activeConfig.statusCode, activeConfig.title]);

  useEffect(() => {
    if (countdown === null || countdown <= 0) return;
    const timer = setInterval(() => {
      setCountdown((prev) => {
        if (prev === null || prev <= 1) {
          clearInterval(timer);
          return 0;
        }
        return prev - 1;
      });
    }, 1000);
    return () => clearInterval(timer);
  }, [countdown]);

  const goHome = () => navigate('/');
  const goBack = () => {
    if (window.history.length > 1) {
      navigate(-1);
    } else {
      navigate('/');
    }
  };
  const reload = () => window.location.reload();

  return {
    config: activeConfig,
    countdown,
    goHome,
    goBack,
    reload,
    navigate,
  };
};
