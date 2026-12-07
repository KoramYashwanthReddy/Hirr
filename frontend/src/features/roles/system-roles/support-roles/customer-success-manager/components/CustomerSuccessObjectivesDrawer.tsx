import React, { useEffect, useState } from 'react';
import { SupportStatusBadge } from '../../common';
import { customerSuccessApi } from '../api/customer-success.api';
import { CustomerObjectiveItem, CustomerRelationshipItem } from '../types/customer-success.types';

interface ObjectivesDrawerProps {
  relationship: CustomerRelationshipItem | null;
  onClose: () => void;
}

export const CustomerSuccessObjectivesDrawer: React.FC<ObjectivesDrawerProps> = ({
  relationship,
  onClose,
}) => {
  const [objectives, setObjectives] = useState<CustomerObjectiveItem[]>([]);

  useEffect(() => {
    if (!relationship) return;
    customerSuccessApi.getObjectives(relationship.id).then((res) => {
      if (res.ok && Array.isArray(res.data)) setObjectives(res.data);
      else setObjectives([]);
    });
  }, [relationship]);

  if (!relationship) return null;

  return (
    <div className="ticket-drawer-backdrop" role="dialog" aria-modal="true" aria-label="Account Objectives">
      <div className="ticket-drawer">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', borderBottom: '1px solid #334155', paddingBottom: 10, marginBottom: 14 }}>
          <h3 style={{ margin: 0, fontSize: 16, color: '#f8fafc' }}>
            {relationship.companyName || relationship.accountName} &mdash; Objectives
          </h3>
          <button type="button" className="ticket-btn ticket-btn-secondary" onClick={onClose}>&times;</button>
        </div>
        {objectives.length === 0 ? (
          <div className="ticket-empty">No success objectives recorded.</div>
        ) : (
          objectives.map((o) => (
            <div key={String(o.id)} style={{ padding: 10, background: '#1e293b', borderRadius: 6, marginBottom: 8, display: 'flex', justifyContent: 'space-between' }}>
              <span>{o.title}</span>
              <SupportStatusBadge value={o.status} />
            </div>
          ))
        )}
      </div>
    </div>
  );
};
