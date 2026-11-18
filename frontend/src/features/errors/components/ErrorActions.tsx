import React from 'react';
import { Link } from 'react-router-dom';
import { ErrorAction } from '../types/errors.types';
import { errorStyles } from '../styles/errors.styles';

interface ErrorActionsProps {
  primaryAction: ErrorAction;
  secondaryActions: ErrorAction[];
  countdown?: number | null;
}

export const ErrorActions: React.FC<ErrorActionsProps> = ({
  primaryAction,
  secondaryActions,
  countdown,
}) => {
  const renderAction = (action: ErrorAction, isPrimary: boolean) => {
    const className = isPrimary ? errorStyles.btnPrimary : errorStyles.btnSecondary;
    const label =
      isPrimary && countdown !== null && countdown !== undefined && countdown > 0
        ? `${action.label} (${countdown}s)`
        : action.label;

    if (action.href) {
      const isInternal = action.href.startsWith('/');
      if (isInternal) {
        return (
          <Link
            key={action.label}
            to={action.href}
            className={className}
            aria-label={action.ariaLabel || action.label}
          >
            {label}
          </Link>
        );
      }
      return (
        <a
          key={action.label}
          href={action.href}
          className={className}
          aria-label={action.ariaLabel || action.label}
        >
          {label}
        </a>
      );
    }

    return (
      <button
        key={action.label}
        type="button"
        onClick={action.onClick}
        className={className}
        aria-label={action.ariaLabel || action.label}
      >
        {label}
      </button>
    );
  };

  return (
    <div className={errorStyles.actionsWrapper}>
      {renderAction(primaryAction, true)}
      {secondaryActions.map((action) => renderAction(action, false))}
    </div>
  );
};
