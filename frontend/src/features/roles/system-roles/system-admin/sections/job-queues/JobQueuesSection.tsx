import React from 'react';
import { JobQueueManager, JobQueueManagerProps } from '../../components/job-queues';

export const JobQueuesSection: React.FC<JobQueueManagerProps> = (props) => {
  return (
    <section aria-label="Asynchronous Job Queues and Worker Pools">
      <JobQueueManager {...props} />
    </section>
  );
};
