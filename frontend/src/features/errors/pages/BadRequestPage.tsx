import React from 'react';
import { ERROR_CONFIGS } from '../data/errors.data';
import { useErrorPage } from '../hooks/useErrorPage';
import { ErrorViewSection } from '../sections/ErrorViewSection';

export const BadRequestPage: React.FC = () => {
  const { config } = useErrorPage({ config: ERROR_CONFIGS[400] });
  return <ErrorViewSection config={config} />;
};
