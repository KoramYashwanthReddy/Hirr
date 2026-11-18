import React from 'react';
import { useErrorPage } from '../hooks/useErrorPage';
import { ErrorViewSection } from '../sections/ErrorViewSection';

export const GenericErrorPage: React.FC = () => {
  const { config } = useErrorPage();
  return <ErrorViewSection config={config} />;
};
