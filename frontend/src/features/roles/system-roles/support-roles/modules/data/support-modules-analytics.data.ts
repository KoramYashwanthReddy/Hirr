import { SupportModuleConfig } from '../types/support-module.types';

const ADMIN_AND_MGR = ['SUPPORT_ADMIN', 'SUPPORT_MANAGER', 'ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN'];

export const ANALYTICS_MODULES: SupportModuleConfig[] = [
  {
    slug: 'support-analytics', title: 'Support Analytics & Operational Reporting',
    subtitle: 'Volume trends, first-response SLAs & resolution velocity', badgeText: 'AN',
    accentColor: '#38bdf8', pillText: 'Analytics', activeNav: 'manager', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/analytics/overview',
  },
  {
    slug: 'support-bi-executive-dashboard', title: 'Support BI & Executive Performance Dashboard',
    subtitle: 'Executive KPIs, CSAT trends & cost-per-resolution intelligence', badgeText: 'BI',
    accentColor: '#c084fc', pillText: 'Executive BI', activeNav: 'manager', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/analytics/bi/summary',
  },
  {
    slug: 'support-executive', title: 'Support Executive Insights',
    subtitle: 'Departmental leadership scorecard & strategic SLA overview', badgeText: 'EX',
    accentColor: '#c084fc', pillText: 'Executive View', activeNav: 'manager', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/analytics/executive/summary',
  },
  {
    slug: 'support-experience-analytics', title: 'Customer Experience & CSAT Analytics',
    subtitle: 'CSAT, CES & repeat-contact rate telemetry', badgeText: 'CX',
    accentColor: '#22d3ee', pillText: 'Experience', activeNav: 'customer-success',
    requiredRoles: ['CUSTOMER_SUCCESS_MANAGER', ...ADMIN_AND_MGR],
    listEndpoint: '/api/v1/support/experience/metrics',
  },
  {
    slug: 'support-forecasting', title: 'Support Demand Forecasting & Capacity',
    subtitle: 'Ticket volume projections, staffing models & seasonal peaks', badgeText: 'FC',
    accentColor: '#a855f7', pillText: 'Forecasting', activeNav: 'manager', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/analytics/forecasting',
  },
  {
    slug: 'support-intelligence', title: 'SLA & Escalation Intelligence',
    subtitle: 'Predictive breach risk, escalation hotspots & root-cause clusters', badgeText: 'SI',
    accentColor: '#c084fc', pillText: 'Intelligence', activeNav: 'manager', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/analytics/intelligence',
  },
  {
    slug: 'support-performance-analytics', title: 'Support Team Performance Analytics',
    subtitle: 'Agent handle time, FCR & SLA attainment scorecards', badgeText: 'PA',
    accentColor: '#38bdf8', pillText: 'Team Analytics', activeNav: 'manager', requiredRoles: ADMIN_AND_MGR,
    listEndpoint: '/api/v1/support/analytics/performance',
  },
  {
    slug: 'support-slo', title: 'Service-Level Objectives (SLO) & Alerting',
    subtitle: 'Error budget burn rates, availability targets & alert thresholds', badgeText: 'SL',
    accentColor: '#38bdf8', pillText: 'SLO Console', activeNav: 'technical',
    requiredRoles: ['TECHNICAL_SUPPORT_SPECIALIST', ...ADMIN_AND_MGR],
    listEndpoint: '/api/v1/support/slo/objectives',
  },
  {
    slug: 'support-observability', title: 'Support Distributed Tracing & Logging',
    subtitle: 'Correlation ID traces, latency histograms & error budgets', badgeText: 'OB',
    accentColor: '#38bdf8', pillText: 'Observability', activeNav: 'technical',
    requiredRoles: ['TECHNICAL_SUPPORT_SPECIALIST', ...ADMIN_AND_MGR],
    listEndpoint: '/api/v1/support/observability/traces',
  },
  {
    slug: 'support-performance', title: 'Performance Optimization & Concurrency',
    subtitle: 'Query latency, connection pool metrics & cache hit ratios', badgeText: 'PF',
    accentColor: '#34d399', pillText: 'Performance', activeNav: 'technical',
    requiredRoles: ['TECHNICAL_SUPPORT_SPECIALIST', ...ADMIN_AND_MGR],
    listEndpoint: '/api/v1/support/performance/metrics',
  },
  {
    slug: 'support-resilience', title: 'Resilience Patterns & Circuit Breakers',
    subtitle: 'Circuit breaker states, bulkhead isolation & retry policies', badgeText: 'RS',
    accentColor: '#34d399', pillText: 'Resilience', activeNav: 'technical',
    requiredRoles: ['TECHNICAL_SUPPORT_SPECIALIST', ...ADMIN_AND_MGR],
    listEndpoint: '/api/v1/support/resilience/breakers',
  },
];
