import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { X } from 'lucide-react';

export const AnnouncementBar: React.FC = () => {
  const [dismissed, setDismissed] = useState<boolean>(() => {
    try {
      return localStorage.getItem('hyrr_announcement_dismissed') === 'true';
    } catch {
      return false;
    }
  });

  if (dismissed) return null;

  const handleDismiss = () => {
    setDismissed(true);
    try {
      localStorage.setItem('hyrr_announcement_dismissed', 'true');
    } catch {}
  };

  return (
    <div className="announcement-bar" role="region" aria-label="Announcement" style={{ position: 'relative' }}>
      <span>
        hyrrapp 2.0 is here — smarter tracking, deeper insights.{' '}
        <Link to="/pricing" style={{ color: '#2563EB', fontWeight: 600, textDecoration: 'underline' }}>
          Learn more &rarr;
        </Link>
      </span>
      <button
        className="announcement-dismiss"
        aria-label="Dismiss announcement"
        onClick={handleDismiss}
        style={{
          position: 'absolute',
          right: '16px',
          top: '50%',
          transform: 'translateY(-50%)',
          background: 'none',
          border: 'none',
          cursor: 'pointer',
          padding: '4px',
          color: 'var(--color-text-muted, #64748B)',
          display: 'flex',
          alignItems: 'center',
        }}
      >
        <X size={14} />
      </button>
    </div>
  );
};

