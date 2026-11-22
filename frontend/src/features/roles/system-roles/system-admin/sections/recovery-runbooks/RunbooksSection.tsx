import React from 'react';
import { RunbookExecutionPanel, RunbookExecutionPanelProps } from '../../components/recovery-runbooks';

export const RunbooksSection: React.FC<RunbookExecutionPanelProps> = (props) => {
  return (
    <section aria-label="Automated Operational Runbooks">
      <RunbookExecutionPanel {...props} />
    </section>
  );
};
