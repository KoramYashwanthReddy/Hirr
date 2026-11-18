import React from 'react';
import { ErrorConfig } from '../types/errors.types';
import { errorStyles } from '../styles/errors.styles';
import { ErrorIconBadge } from './ErrorIconBadge';
import { ErrorActions } from './ErrorActions';

interface ErrorCardProps {
  config: ErrorConfig;
  countdown?: number | null;
}

export const ErrorCard: React.FC<ErrorCardProps> = ({ config, countdown }) => {
  const { badgeText, badgeColor, title, description, iconType, iconBgColor, primaryAction, secondaryActions } =
    config;

  return (
    <div className={errorStyles.card} role="region" aria-labelledby="error-card-title">
      <ErrorIconBadge type={iconType} bgColor={iconBgColor} />

      <div>
        <span
          className={`${errorStyles.badge} ${badgeColor.bg} ${badgeColor.text} ${badgeColor.border}`}
        >
          {badgeText}
        </span>
      </div>

      <h1 id="error-card-title" className={errorStyles.title}>
        {title}
      </h1>

      <p className={errorStyles.description}>{description}</p>

      <ErrorActions
        primaryAction={primaryAction}
        secondaryActions={secondaryActions}
        countdown={countdown}
      />
    </div>
  );
};
