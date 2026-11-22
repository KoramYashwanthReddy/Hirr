import React from 'react';
import { ClusterMetricsCard, ClusterMetricsCardProps } from '../../components/cluster-nodes';

export const ClusterMetricsSection: React.FC<ClusterMetricsCardProps> = (props) => {
  return (
    <section aria-label="Cluster Infrastructure & Compute Telemetry">
      <ClusterMetricsCard {...props} />
    </section>
  );
};
