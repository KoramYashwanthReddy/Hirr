import React from 'react';
import { CompanyIntelligenceWorkspace } from '../../common/components/intelligence/CompanyIntelligenceWorkspace';

export interface OwnerAnalyticsSectionProps {
  mode: 'analytics' | 'intelligence';
}

export const OwnerAnalyticsSection: React.FC<OwnerAnalyticsSectionProps> = ({ mode }) => (
  <CompanyIntelligenceWorkspace mode={mode} />
);
