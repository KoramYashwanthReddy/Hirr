import React from 'react';
import { PlatformMetricsCard, PlatformMetricsCardProps } from '../../components/overview';

export const PlatformMetricsSection: React.FC<PlatformMetricsCardProps> = (props) => {
  return (
    <section aria-label="Platform Directory Metrics">
      <PlatformMetricsCard {...props} />
    </section>
  );
};
