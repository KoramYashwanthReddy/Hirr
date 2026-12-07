import React from 'react';
import { SupportKpiItem } from '../types/support-common.types';

interface SupportKpiGridProps {
  items: SupportKpiItem[];
}

export const SupportKpiGrid: React.FC<SupportKpiGridProps> = ({ items }) => {
  return (
    <section aria-label="Key Performance Metrics" className="ticket-kpi-grid">
      {items.map((item) => (
        <div key={item.id} className="ticket-kpi-card">
          <div className="ticket-kpi-label">{item.label}</div>
          <div
            className="ticket-kpi-value"
            style={item.valueColor ? { color: item.valueColor } : undefined}
          >
            {item.value}
          </div>
          <div className="ticket-kpi-subtitle">{item.subtitle}</div>
        </div>
      ))}
    </section>
  );
};
