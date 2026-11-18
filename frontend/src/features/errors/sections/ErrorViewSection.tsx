import React from 'react';
import { ErrorConfig } from '../types/errors.types';
import { errorStyles } from '../styles/errors.styles';
import { ErrorHeader } from '../components/ErrorHeader';
import { ErrorFooter } from '../components/ErrorFooter';
import { ErrorCard } from '../components/ErrorCard';

interface ErrorViewSectionProps {
  config: ErrorConfig;
  countdown?: number | null;
}

export const ErrorViewSection: React.FC<ErrorViewSectionProps> = ({ config, countdown }) => {
  return (
    <div className={errorStyles.container}>
      <ErrorHeader />
      <main id="main-content" className={errorStyles.main} role="main">
        <ErrorCard config={config} countdown={countdown} />
      </main>
      <ErrorFooter />
    </div>
  );
};
