import React from 'react';
import { LegalDocumentLayout } from '../components/LegalDocumentLayout';
import { TERMS_DOCUMENT_DATA } from '../data/terms.data';

export const TermsPage: React.FC = () => {
  return <LegalDocumentLayout data={TERMS_DOCUMENT_DATA} />;
};
