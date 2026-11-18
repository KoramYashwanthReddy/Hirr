import React from 'react';
import { LegalDocumentLayout } from '../components/LegalDocumentLayout';
import { PRIVACY_DOCUMENT_DATA } from '../data/privacy.data';

export const PrivacyPage: React.FC = () => {
  return <LegalDocumentLayout data={PRIVACY_DOCUMENT_DATA} />;
};
