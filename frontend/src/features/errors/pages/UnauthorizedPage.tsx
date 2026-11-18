import React from 'react';
import { ERROR_CONFIGS } from '../data/errors.data';
import { useErrorPage } from '../hooks/useErrorPage';
import { ErrorViewSection } from '../sections/ErrorViewSection';

export const UnauthorizedPage: React.FC = () => {
  const { config } = useErrorPage({ config: ERROR_CONFIGS[401] });
  return <ErrorViewSection config={config} />;
};
