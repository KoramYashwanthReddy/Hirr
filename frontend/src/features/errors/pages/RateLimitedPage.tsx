import React from 'react';
import { ERROR_CONFIGS } from '../data/errors.data';
import { useErrorPage } from '../hooks/useErrorPage';
import { ErrorViewSection } from '../sections/ErrorViewSection';

export const RateLimitedPage: React.FC = () => {
  const { config, countdown } = useErrorPage({
    config: ERROR_CONFIGS[429],
    autoCountdownSeconds: 30,
  });
  return <ErrorViewSection config={config} countdown={countdown} />;
};
