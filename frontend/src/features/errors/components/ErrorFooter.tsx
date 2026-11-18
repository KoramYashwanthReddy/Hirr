import React from 'react';
import { Link } from 'react-router-dom';
import { errorStyles } from '../styles/errors.styles';

export const ErrorFooter: React.FC = () => {
  return (
    <footer className={errorStyles.footer}>
      <div>© {new Date().getFullYear()} Hirr Technologies, Inc. All rights reserved.</div>
      <div className={errorStyles.footerLinks}>
        <Link to="/privacy" className={errorStyles.footerLink}>
          Privacy
        </Link>
        <span>•</span>
        <Link to="/terms" className={errorStyles.footerLink}>
          Terms
        </Link>
        <span>•</span>
        <Link to="/system-status" className={errorStyles.footerLink}>
          System Status
        </Link>
      </div>
    </footer>
  );
};
