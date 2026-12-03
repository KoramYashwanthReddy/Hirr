export interface AutomationRuleItem {
  id: number;
  ruleCode?: string;
  name: string;
  description?: string;
  eventType: string;
  actionType: string;
  enabled: boolean;
  priority: number;
  conditions?: string;
  actionConfig?: string;
  module?: string;
  ruleType?: string;
  priorityStr?: string;
  triggerEvent?: string;
  triggerMode?: string;
  scope?: string;
  delayMinutes?: number;
  conditionStrategy?: string;
  recipients?: string;
  emailTemplate?: string;
  calendarIntegration?: string;
  tags?: string;
  appliesTo?: string;
  createdBy?: string;
  status: string;
  executions: number;
  lastRun?: string;
  successRate?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface AutomationStats {
  totalRules: number;
  activeRules: number;
  pausedRules: number;
  failedExecutions: number;
}

export interface CreateAutomationRulePayload {
  name: string;
  ruleCode?: string;
  description?: string;
  eventType: string;
  actionType: string;
  enabled?: boolean;
  priority?: number;
  conditions?: string;
  actionConfig?: string;
  module?: string;
  scope?: string;
  delayMinutes?: number;
}

export interface AutomationExecutionItem {
  id: number;
  eventId?: string;
  ruleId?: number;
  actionType: string;
  userId?: number;
  status: string;
  attemptCount: number;
  nextAttemptAt?: string;
  startedAt?: string;
  completedAt?: string;
  failureReason?: string;
  createdAt?: string;
}

export interface EmergencyControlStatus {
  globalKillSwitchActive: boolean;
  globalKillSwitchReason?: string;
  globalKillSwitchUpdatedBy?: string;
  globalKillSwitchUpdatedAt?: string;
  disabledActionTypes: string[];
  pausedWorkflowsCount: number;
  totalWorkflowsCount: number;
}

export interface UpdateEmergencyControlPayload {
  globalKillSwitchActive?: boolean;
  reason: string;
  actionType?: string;
  actionTypeDisabled?: boolean;
}

export interface ConditionEvaluationDetail {
  field: string;
  operator: string;
  expectedValue: string;
  actualValue: string;
  matched: boolean;
  evaluationNote?: string;
}

export interface WorkflowDryRunResult {
  workflowId?: number;
  workflowName?: string;
  eventType?: string;
  triggerMatched: boolean;
  conditionsMatched: boolean;
  conditionDetails: ConditionEvaluationDetail[];
  proposedAction?: string;
  proposedActionPayload?: Record<string, unknown>;
  simulatedSideEffects: string[];
  prohibitedSideEffectsPrevented: boolean;
  overallStatus: string;
  validationErrors: string[];
  evaluationTimestamp?: string;
}

export interface WorkflowDryRunPayload {
  workflowId?: number;
  eventType: string;
  eventPayload: Record<string, unknown>;
}

export interface EmergencyAuditItem {
  id: number;
  controlType: string;
  actionTarget?: string;
  previousState?: string;
  newState?: string;
  reason?: string;
  updatedBy?: string;
  timestamp: string;
}

export interface AutomationCatalogItem {
  triggers: Record<string, string>;
  actions: Record<string, string>;
  unsupportedActions?: string[];
  scope?: string;
}

export interface AutomationInvestigationItem {
  id: string;
  incidentRef: string;
  sourceModule: string;
  failureCategory: string;
  status: string;
  severity: string;
  assignedTo?: string;
  rootCauseNotes?: string;
  remediatedAt?: string;
  createdAt: string;
}
