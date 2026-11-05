import React from 'react';
import { LiveApplicationsSection } from './LiveApplicationsSection';

/**
 * Re-export LiveApplicationsSection as AnalyticsSection for backward-compatibility
 * without showing any dashboards or internal admin charts.
 */
export const AnalyticsSection: React.FC = () => {
  return <LiveApplicationsSection />;
};
