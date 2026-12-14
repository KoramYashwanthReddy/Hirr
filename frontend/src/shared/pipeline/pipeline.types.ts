export interface PipelineDomainOption {
  domainKey: string;
  label: string;
  description: string;
  scope: 'USER' | 'COMPANY' | 'SYSTEM' | string;
}

export interface PipelineCard {
  id: number;
  referenceCode?: string;
  title: string;
  subtitle?: string;
  stageKey: string;
  priority?: string;
  assignee?: string;
  tenantOrOrg?: string;
  updatedAt?: string;
  allowedNextStages: string[];
  metadata?: Record<string, string>;
}

export interface PipelineColumn {
  stageKey: string;
  label: string;
  count: number;
  cards: PipelineCard[];
}

export interface PipelineJobOption {
  jobId: number;
  title: string;
  status?: string;
}

export interface EnterprisePipelineBoard {
  domainKey: string;
  domainLabel: string;
  activeRole: string;
  selectedJobId?: number;
  selectedJobTitle?: string;
  totalItems: number;
  availableDomains: PipelineDomainOption[];
  availableJobs?: PipelineJobOption[];
  columns: PipelineColumn[];
}

export interface PipelineTransitionPayload {
  domainKey: string;
  itemId: number;
  targetStage: string;
  notes?: string;
}
