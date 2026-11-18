import React from 'react';
import { Link } from 'react-router-dom';
import { errorStyles } from '../styles/errors.styles';

export const ErrorHeader: React.FC = () => {
  return (
    <header className={errorStyles.header}>
      <Link to="/" className={errorStyles.logoLink} aria-label="Hyrr Home">
        Hirr.
      </Link>
    </header>
  );
};
