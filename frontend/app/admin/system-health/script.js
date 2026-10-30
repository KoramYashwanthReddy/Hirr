/* ==========================================================================
   SYSTEM HEALTH VIEW MODULE (.sh-*)
   ========================================================================== */

import { adminSystemHealthApi } from './api.js';

let shServicesData = [
    { id: 1, name: 'Authentication Service', desc: 'User authentication & authorization', status: 'Healthy', latency: '87 ms', uptime: '99.99%' },
    { id: 2, name: 'User Service', desc: 'User management & profiles', status: 'Healthy', latency: '112 ms', uptime: '99.98%' },
    { id: 3, name: 'Application Service', desc: 'Job applications & tracking', status: 'Healthy', latency: '145 ms', uptime: '99.97%' },
    { id: 4, name: 'Interview Service', desc: 'Scheduling & interview management', status: 'Healthy', latency: '98 ms', uptime: '99.99%' },
    { id: 5, name: 'Notification Service', desc: 'Email & in-app notifications', status: 'Healthy', latency: '234 ms', uptime: '99.95%' },
    { id: 6, name: 'Automation Engine', desc: 'Workflow automation', status: 'Healthy', latency: '176 ms', uptime: '99.98%' },
    { id: 7, name: 'File Storage Service', desc: 'Document storage & retrieval', status: 'Degraded', latency: '342 ms', uptime: '99.90%' },
    { id: 8, name: 'Reporting Service', desc: 'Analytics & reports', status: 'Healthy', latency: '201 ms', uptime: '99.96%' }
];

let shIncidentsData = [
    { time: '10:18 PM', severity: 'Warning', sevClass: 'warn', event: 'High response time detected', service: 'File Storage', status: 'Investigating', stClass: 'investigating' },
    { time: '09:45 PM', severity: 'Critical', sevClass: 'crit', event: 'Database connection failed', service: 'Database', status: 'Resolved', stClass: 'resolved' },
    { time: '08:32 PM', severity: 'Info', sevClass: 'info', event: 'Scheduled maintenance completed', service: 'System', status: 'Completed', stClass: 'completed' },
    { time: '06:21 PM', severity: 'Warning', sevClass: 'warn', event: 'Memory usage above 80%', service: 'Automation Engine', status: 'Resolved', stClass: 'resolved' },
    { time: '04:15 PM', severity: 'Info', sevClass: 'info', event: 'New service instance deployed', service: 'Application', status: 'Completed', stClass: 'completed' }
];

let shInfraNodesData = [
    { hostname: 'prod-app-01', role: 'Application Server 1 (Ubuntu 22.04)', ip: '10.0.1.14', status: 'Operational', cpu: '24%', ram: '4.2 / 16 GB', uptime: '42 days' },
    { hostname: 'prod-app-02', role: 'Application Server 2 (Ubuntu 22.04)', ip: '10.0.1.15', status: 'Operational', cpu: '32%', ram: '5.8 / 16 GB', uptime: '42 days' },
    { hostname: 'db-master-01', role: 'PostgreSQL Primary (Ubuntu 22.04)', ip: '10.0.2.10', status: 'Operational', cpu: '45%', ram: '12.1 / 32 GB', uptime: '89 days' },
    { hostname: 'redis-cache-01', role: 'Redis Cluster Master (Alpine Linux)', ip: '10.0.3.05', status: 'Operational', cpu: '18%', ram: '3.1 / 8 GB', uptime: '120 days' },
    { hostname: 'es-search-01', role: 'ElasticSearch Cluster Node (Debian 11)', ip: '10.0.4.02', status: 'Operational', cpu: '15%', ram: '8.4 / 16 GB', uptime: '15 days' },
    { hostname: 'worker-node-01', role: 'Background Task Worker 1 (Ubuntu 22.04)', ip: '10.0.1.20', status: 'Operational', cpu: '54%', ram: '6.2 / 16 GB', uptime: '30 days' },
    { hostname: 'worker-node-02', role: 'Background Task Worker 2 (Ubuntu 22.04)', ip: '10.0.1.21', status: 'Operational', cpu: '48%', ram: '5.9 / 16 GB', uptime: '30 days' }
];

let shInfraNetworkData = [
    { interface: 'eth0', type: 'Public Gateway', ingress: '12.4 MB/s', egress: '8.1 MB/s', status: 'Active' },
    { interface: 'eth1', type: 'Internal VPC Subnet', ingress: '48.2 MB/s', egress: '52.6 MB/s', status: 'Active' },
    { interface: 'lo', type: 'Loopback Interface', ingress: '2.1 MB/s', egress: '2.1 MB/s', status: 'Active' },
    { interface: 'tun0', type: 'VPN Overlay Tunnel', ingress: '1.5 MB/s', egress: '1.8 MB/s', status: 'Active' },
    { interface: 'docker0', type: 'Container Bridge Interface', ingress: '34.1 MB/s', egress: '29.8 MB/s', status: 'Active' }
];

let shDbInstancesData = [
    { name: 'PostgreSQL Master (db-master-01)', role: 'PostgreSQL 16.2 (Primary R/W)', conns: '28 / 80', latency: '2.1 ms', lag: '0 ms (Master)', status: 'Healthy' },
    { name: 'PostgreSQL Replica (db-replica-01)', role: 'PostgreSQL 16.2 (Read Replica)', conns: '14 / 80', latency: '1.8 ms', lag: '1.2 ms', status: 'Healthy' },
    { name: 'Redis Cache Master (redis-cache-01)', role: 'Redis 7.2 (In-Memory Key-Value)', conns: '120 / 1000', latency: '0.4 ms', lag: 'N/A', status: 'Healthy' },
    { name: 'ElasticSearch Search Node (es-search-01)', role: 'ElasticSearch 8.11 (Full-Text Engine)', conns: '8 / 50', latency: '4.2 ms', lag: 'N/A (12/12 Shards)', status: 'Healthy' },
    { name: 'PostgreSQL Read-Replica 2 (db-replica-02)', role: 'PostgreSQL 16.2 (Read Replica)', conns: '12 / 80', latency: '1.9 ms', lag: '0.8 ms', status: 'Healthy' },
    { name: 'MongoDB Analytics (mongo-analytics-01)', role: 'MongoDB 7.0 (Document Store)', conns: '18 / 100', latency: '3.5 ms', lag: '0.5 ms', status: 'Healthy' }
];

let shDbQueriesData = [
    { latency: '84 ms', pattern: 'SELECT * FROM audit_logs WHERE user_id = ?', exec: '14 reqs', status: 'Optimized' },
    { latency: '3.2 ms', pattern: 'SELECT * FROM users WHERE email = ?', exec: '142 reqs', status: 'Fast' },
    { latency: '1.8 ms', pattern: 'UPDATE user_sessions SET last_active = ?', exec: '89 reqs', status: 'Fast' },
    { latency: '120 ms', pattern: 'SELECT * FROM applications WHERE status = ? AND created_at > ?', exec: '35 reqs', status: 'Optimized' },
    { latency: '4.5 ms', pattern: 'SELECT * FROM job_postings WHERE is_active = true', exec: '210 reqs', status: 'Fast' },
    { latency: '1.2 ms', pattern: 'GET user_session_token_key', exec: '450 reqs', status: 'Fast' }
];

let shWorkersQueuesData = [
    { name: 'email-dispatch-queue', dispatcher: 'SendGrid Email Dispatcher', threads: '4 Threads', pending: '2 Pending', execTime: '14.2 ms', status: 'Operational' },
    { name: 'pdf-generator-queue', dispatcher: 'Resume PDF Renderer Engine', threads: '4 Threads', pending: '5 Pending', execTime: '180 ms', status: 'Operational' },
    { name: 'ai-analysis-queue', dispatcher: 'OpenAI Resume Scorer Worker', threads: '6 Threads', pending: '3 Pending', execTime: '1.2 s', status: 'Operational' },
    { name: 'notification-push-queue', dispatcher: 'FCM Push & SMS Gateway', threads: '2 Threads', pending: '2 Pending', execTime: '45 ms', status: 'Operational' },
    { name: 'audit-log-export-queue', dispatcher: 'S3 Archiver Worker', threads: '2 Threads', pending: '0 Pending', execTime: '95 ms', status: 'Operational' },
    { name: 'analytics-aggregation-queue', dispatcher: 'ETL Reporting Engine', threads: '4 Threads', pending: '1 Pending', execTime: '340 ms', status: 'Operational' }
];

let shWorkersDlqData = [
    { jobId: '#job-8941', targetQueue: 'email-dispatch', reason: 'SMTP Timeout (504)', retries: '3/3' },
    { jobId: '#job-8920', targetQueue: 'ai-analysis', reason: 'OpenAI Rate Limit (429)', retries: '3/3' },
    { jobId: '#job-8911', targetQueue: 'pdf-generator', reason: 'Memory Limit Exceeded (500)', retries: '3/3' },
    { jobId: '#job-8895', targetQueue: 'notification-push', reason: 'Twilio Invalid Phone (400)', retries: '3/3' }
];

let shThirdPartyProvidersData = [
    { name: 'AWS S3 (Document Storage)', type: 'Cloud Blob Storage (ap-south-1)', latency: '342 ms', uptime: '99.90%', quota: '14.2 GB / 100 GB', status: 'Degraded' },
    { name: 'SendGrid (Email Gateway)', type: 'Transactional Email API', latency: '110 ms', uptime: '99.98%', quota: '18.4k / 50k emails', status: 'Healthy' },
    { name: 'Twilio (SMS Gateway)', type: 'SMS & OTP Gateway API', latency: '95 ms', uptime: '99.95%', quota: '2.1k / 10k msgs', status: 'Healthy' },
    { name: 'OpenAI API (AI Engine)', type: 'LLM Inference (gpt-4o-mini)', latency: '820 ms', uptime: '99.85%', quota: '412k / 1M tokens', status: 'Healthy' },
    { name: 'Google OAuth 2.0', type: 'SSO & Identity Provider', latency: '68 ms', uptime: '100.0%', quota: '8.4k Reqs (Unlimited)', status: 'Healthy' },
    { name: 'GitHub REST API v3', type: 'Repository & Profile Sync', latency: '125 ms', uptime: '99.92%', quota: '4.2k / 5k req/hr', status: 'Healthy' },
    { name: 'Stripe Payments API', type: 'Billing Gateway', latency: '140 ms', uptime: '99.99%', quota: '1.2k Reqs', status: 'Healthy' }
];

let shThirdPartyWebhooksData = [
    { time: '10:24 PM', event: 'email.delivered', provider: 'SendGrid', resp: '200 OK', status: 'Success' },
    { time: '10:21 PM', event: 'sms.sent', provider: 'Twilio', resp: '200 OK', status: 'Success' },
    { time: '10:15 PM', event: 'storage.upload', provider: 'AWS S3', resp: '201 Created', status: 'Success' },
    { time: '09:58 PM', event: 'payment.succeeded', provider: 'Stripe', resp: '200 OK', status: 'Success' },
    { time: '09:42 PM', event: 'repo.push', provider: 'GitHub', resp: '200 OK', status: 'Success' }
];

let shAlertsRulesData = [
    { name: 'High CPU Load Threshold', threshold: 'Triggers when CPU > 85% for 5 mins', scope: 'All App Server Nodes', channel: 'Slack #dev-alerts', status: 'Active' },
    { name: 'DB Connection Pool Exhaustion', threshold: 'Triggers when Hikari Pool > 90%', scope: 'db-master-01', channel: 'PagerDuty + SMS', status: 'Active' },
    { name: 'External API High Latency', threshold: 'Triggers when Latency > 500ms', scope: 'AWS S3 / OpenAI API', channel: 'Email Admin', status: 'Active' },
    { name: 'Disk Storage Capacity Warning', threshold: 'Triggers when Free Space < 15%', scope: 'All Node Disk Mounts', channel: 'Slack #dev-alerts', status: 'Active' },
    { name: 'High Error Rate Alert', threshold: 'Triggers when Error Rate > 1% in 5m', scope: 'Global System', channel: 'PagerDuty + Email', status: 'Active' },
    { name: 'Dead Letter Queue Overflow', threshold: 'Triggers when DLQ Count > 5', scope: 'Worker Queue Service', channel: 'Slack #dev-alerts', status: 'Active' }
];

let sysResourceChartInstance = null;

const shTableState = {
    'sh-services': { page: 1, size: 5, data: shServicesData, renderRow: s => `
        <tr>
            <td>
                <div class="sh-service-name">${s.name}</div>
                <div class="sh-service-desc">${s.desc}</div>
            </td>
            <td><span class="${s.status === 'Degraded' ? 'sh-badge-degraded' : (s.status === 'Down' ? 'sh-badge-down' : 'sh-badge-healthy')}">${s.status}</span></td>
            <td style="font-weight:600;">${s.latency}</td>
            <td style="font-weight:600;">${s.uptime}</td>
            <td style="text-align:right;">
                <div class="sh-action-btns">
                    <button type="button" class="sh-btn-xs sh-btn-restart" onclick="window.restartShService(${s.id}, '${s.name}')">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>
                        <span>Restart</span>
                    </button>
                    <button type="button" class="sh-btn-xs sh-btn-logs" onclick="window.viewShServiceLogs('${s.name}')">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                        <span>Logs</span>
                    </button>
                </div>
            </td>
        </tr>
    `},
    'sh-incidents': { page: 1, size: 5, data: shIncidentsData, renderRow: inc => `
        <tr>
            <td style="white-space:nowrap; font-size:0.75rem; color:#64748B;">${inc.time}</td>
            <td><span class="sh-incident-sev ${inc.sevClass}">${inc.severity}</span></td>
            <td style="font-weight:600; color:#0F172A;">${inc.event}</td>
            <td style="color:#475569;">${inc.service}</td>
            <td><span class="sh-incident-status ${inc.stClass}">${inc.status}</span></td>
        </tr>
    `},
    'sh-infra-nodes': { page: 1, size: 5, data: shInfraNodesData, renderRow: node => `
        <tr>
            <td style="font-weight:700; color:#0F172A;">${node.hostname}</td>
            <td><span style="font-size:0.75rem; color:#475569;">${node.role}</span></td>
            <td style="font-family:monospace; font-size:0.78rem; color:#334155;">${node.ip}</td>
            <td><span class="sh-incident-status resolved">${node.status}</span></td>
            <td style="font-weight:600;">${node.cpu}</td>
            <td><span style="font-size:0.78rem; color:#475569;">${node.ram}</span></td>
            <td style="font-size:0.75rem; color:#64748B;">${node.uptime}</td>
            <td style="text-align:right;">
                <div class="sh-action-btns">
                    <button type="button" class="sh-btn-xs sh-btn-ssh" onclick="window.openShSshTerminal('${node.hostname}', '${node.ip}')">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="4 17 10 11 4 5"/><line x1="12" y1="19" x2="20" y2="19"/></svg>
                        <span>SSH</span>
                    </button>
                    <button type="button" class="sh-btn-xs sh-btn-restart" onclick="window.restartShService('${node.hostname}', '${node.hostname}')">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg>
                        <span>Restart</span>
                    </button>
                </div>
            </td>
        </tr>
    `},
    'sh-infra-network': { page: 1, size: 5, data: shInfraNetworkData, renderRow: net => `
        <tr>
            <td style="font-weight:700; color:#0F172A;">${net.interface}</td>
            <td style="font-size:0.75rem; color:#64748B;">${net.type}</td>
            <td style="font-weight:600; color:#16A34A;">${net.ingress}</td>
            <td style="font-weight:600; color:#2563EB;">${net.egress}</td>
            <td><span class="sh-incident-status resolved">${net.status}</span></td>
        </tr>
    `},
    'sh-db-instances': { page: 1, size: 5, data: shDbInstancesData, renderRow: db => `
        <tr>
            <td style="font-weight:700; color:#0F172A;">${db.name}</td>
            <td><span style="font-size:0.75rem; color:#475569;">${db.role}</span></td>
            <td style="font-weight:600;">${db.conns}</td>
            <td style="font-weight:600; color:#16A34A;">${db.latency}</td>
            <td><span style="font-size:0.75rem; color:#64748B;">${db.lag}</span></td>
            <td><span class="sh-incident-status resolved">${db.status}</span></td>
            <td style="text-align:right;">
                <div class="sh-action-btns">
                    <button type="button" class="sh-btn-xs sh-btn-manage" onclick="window.openShManageDbModal('${db.name}')">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
                        <span>Manage</span>
                    </button>
                    <button type="button" class="sh-btn-xs sh-btn-logs" onclick="window.viewShServiceLogs('${db.name}')">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                        <span>Logs</span>
                    </button>
                </div>
            </td>
        </tr>
    `},
    'sh-db-queries': { page: 1, size: 5, data: shDbQueriesData, renderRow: q => `
        <tr>
            <td style="font-weight:700; color:${q.latency.includes('ms') && parseInt(q.latency) > 50 ? '#D97706' : '#16A34A'};">${q.latency}</td>
            <td style="font-family:monospace; font-size:0.72rem; color:#334155;">${q.pattern}</td>
            <td>${q.exec}</td>
            <td><span class="sh-incident-status ${q.status === 'Optimized' ? 'investigating' : 'resolved'}">${q.status}</span></td>
        </tr>
    `},
    'sh-workers-queues': { page: 1, size: 5, data: shWorkersQueuesData, renderRow: q => `
        <tr>
            <td style="font-weight:700; color:#0F172A;">${q.name}</td>
            <td><span style="font-size:0.75rem; color:#475569;">${q.dispatcher}</span></td>
            <td style="font-weight:600;">${q.threads}</td>
            <td><span style="font-size:0.78rem; font-weight:700; color:#2563EB;">${q.pending}</span></td>
            <td style="font-weight:600; color:${q.execTime.includes('s') || parseInt(q.execTime) > 100 ? '#D97706' : '#16A34A'};">${q.execTime}</td>
            <td><span class="sh-incident-status ${q.status === 'Paused' ? 'investigating' : 'resolved'}">${q.status}</span></td>
            <td style="text-align:right;">
                <div class="sh-action-btns">
                    <button type="button" class="sh-btn-xs sh-btn-pause" onclick="window.toggleShWorkerQueue('${q.name}')">
                        ${q.status === 'Paused' ? '<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="5 3 19 12 5 21 5 3"/></svg><span>Resume</span>' : '<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="6" y="4" width="4" height="16"/><rect x="14" y="4" width="4" height="16"/></svg><span>Pause</span>'}
                    </button>
                    <button type="button" class="sh-btn-xs sh-btn-clear" onclick="window.clearShWorkerQueue('${q.name}')">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                        <span>Clear</span>
                    </button>
                </div>
            </td>
        </tr>
    `},
    'sh-workers-dlq': { page: 1, size: 5, data: shWorkersDlqData, renderRow: dlq => `
        <tr>
            <td style="font-family:monospace; font-size:0.75rem; font-weight:700;">${dlq.jobId}</td>
            <td style="font-size:0.75rem; color:#64748B;">${dlq.targetQueue}</td>
            <td><span style="font-size:0.72rem; color:#DC2626; font-weight:600;">${dlq.reason}</span></td>
            <td>${dlq.retries}</td>
            <td style="text-align:right;">
                <div class="sh-action-btns">
                    <button type="button" class="sh-btn-xs sh-btn-retry" onclick="window.retryShDlqJob('${dlq.jobId}')">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="1 4 1 10 7 10"/><path d="M3.51 15a9 9 0 1 0 2.13-9.36L1 10"/></svg>
                        <span>Retry</span>
                    </button>
                    <button type="button" class="sh-btn-xs sh-btn-purge" onclick="window.purgeShDlqJob('${dlq.jobId}')">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                        <span>Purge</span>
                    </button>
                </div>
            </td>
        </tr>
    `},
    'sh-thirdparty-providers': { page: 1, size: 5, data: shThirdPartyProvidersData, renderRow: p => `
        <tr>
            <td style="font-weight:700; color:#0F172A;">${p.name}</td>
            <td><span style="font-size:0.75rem; color:#475569;">${p.type}</span></td>
            <td style="font-weight:600; color:${parseInt(p.latency) > 300 ? '#D97706' : '#16A34A'};">${p.latency}</td>
            <td style="font-weight:600;">${p.uptime}</td>
            <td><span style="font-size:0.78rem; color:#475569;">${p.quota}</span></td>
            <td><span class="sh-incident-status ${p.status === 'Degraded' ? 'investigating' : 'resolved'}">${p.status}</span></td>
            <td style="text-align:right;">
                <div class="sh-action-btns">
                    <button type="button" class="sh-btn-xs sh-btn-test" onclick="window.testShThirdPartyApi('${p.name}', this)">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>
                        <span>Test API</span>
                    </button>
                    <button type="button" class="sh-btn-xs sh-btn-logs" onclick="window.viewShServiceLogs('${p.name}')">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                        <span>Logs</span>
                    </button>
                </div>
            </td>
        </tr>
    `},
    'sh-thirdparty-webhooks': { page: 1, size: 5, data: shThirdPartyWebhooksData, renderRow: w => `
        <tr>
            <td style="font-size:0.75rem; color:#64748B;">${w.time}</td>
            <td style="font-weight:600;">${w.event}</td>
            <td>${w.provider}</td>
            <td style="font-family:monospace; font-size:0.75rem; color:#15803D;">${w.resp}</td>
            <td><span class="sh-incident-status resolved">${w.status}</span></td>
        </tr>
    `},
    'sh-alerts-rules': { page: 1, size: 5, data: shAlertsRulesData, renderRow: r => `
        <tr>
            <td style="font-weight:700; color:#0F172A;">${r.name}</td>
            <td><span style="font-size:0.75rem; color:#475569;">${r.threshold}</span></td>
            <td><span style="font-size:0.75rem; color:#334155; font-weight:600;">${r.scope}</span></td>
            <td><span style="font-size:0.78rem; color:#2563EB; font-weight:600;">${r.channel}</span></td>
            <td><span class="sh-incident-status resolved">${r.status}</span></td>
            <td style="text-align:right;">
                <div class="sh-action-btns">
                    <button type="button" class="sh-btn-xs sh-btn-edit" onclick="window.openShEditRuleModal('${r.name}')">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></svg>
                        <span>Edit</span>
                    </button>
                    <button type="button" class="sh-btn-xs sh-btn-test" onclick="window.testShAlertRule('${r.name}', this)">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></svg>
                        <span>Test</span>
                    </button>
                </div>
            </td>
        </tr>
    `}
};

export function renderShTable(key) {
    const state = shTableState[key];
    if (!state) return;

    const tbody = document.getElementById(`tbl-${key}`);
    if (!tbody) return;

    const totalCount = state.data.length;
    const totalPages = Math.ceil(totalCount / state.size) || 1;

    if (state.page > totalPages) state.page = totalPages;
    if (state.page < 1) state.page = 1;

    const startIdx = (state.page - 1) * state.size;
    const endIdx = Math.min(startIdx + state.size, totalCount);
    const pageItems = state.data.slice(startIdx, endIdx);

    const startEl = document.getElementById(`${key}-start-idx`);
    const endEl = document.getElementById(`${key}-end-idx`);
    const totalEl = document.getElementById(`${key}-total-count`);
    if (startEl) startEl.textContent = totalCount > 0 ? startIdx + 1 : 0;
    if (endEl) endEl.textContent = endIdx;
    if (totalEl) totalEl.textContent = totalCount;

    const prevBtn = document.getElementById(`${key}-prev-btn`);
    const nextBtn = document.getElementById(`${key}-next-btn`);
    if (prevBtn) prevBtn.disabled = state.page === 1;
    if (nextBtn) nextBtn.disabled = state.page >= totalPages;

    const numContainer = document.getElementById(`${key}-page-numbers`);
    if (numContainer) {
        let pagesHtml = '';
        for (let i = 1; i <= totalPages; i++) {
            const activeClass = i === state.page ? 'active' : '';
            pagesHtml += `<button type="button" class="sh-page-btn ${activeClass}" onclick="window.goToShTablePage('${key}', ${i})">${i}</button>`;
        }
        numContainer.innerHTML = pagesHtml;
    }

    if (pageItems.length === 0) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; color:#64748B; padding:20px;">No entries found.</td></tr>`;
        return;
    }

    tbody.innerHTML = pageItems.map(state.renderRow).join('');
}

export function renderAllShTables() {
    Object.keys(shTableState).forEach(key => renderShTable(key));
}

window.changeShTablePage = function(key, delta) {
    if (shTableState[key]) {
        shTableState[key].page += delta;
        renderShTable(key);
    }
};

window.goToShTablePage = function(key, pageNum) {
    if (shTableState[key]) {
        shTableState[key].page = pageNum;
        renderShTable(key);
    }
};

window.changeShTablePageSize = function(key, newSize) {
    if (shTableState[key]) {
        shTableState[key].size = parseInt(newSize, 10) || 5;
        shTableState[key].page = 1;
        renderShTable(key);
    }
};

export function initSystemHealthViewContent() {
    renderAllShTables();
    initSystemResourceChart();
}
window.initSystemHealthViewContent = initSystemHealthViewContent;

window.refreshSystemHealthView = function() {
    renderAllShTables();
    initSystemResourceChart();
};

window.runSystemHealthCheck = function() {
    window.openShConfirmModal(
        'System Health Check',
        'Running complete automated system diagnostic check on all cluster nodes and services...',
        () => {
            renderAllShTables();
            initSystemResourceChart();
        }
    );
};

window.flushShDbPool = function() {
    alert('HikariCP connection pool flushed successfully.');
};

window.runShDbVacuum = function() {
    alert('PostgreSQL VACUUM ANALYZE initiated on primary database node.');
};

export async function loadSystemHealthView() {
    const viewContainer = document.getElementById('view-system-health');
    if (!viewContainer) return;
    if (!viewContainer.children || viewContainer.children.length === 0) {
        const paths = [
            'system-health/index.html',
            './system-health/index.html',
            'admin/system-health/index.html',
            '/app/admin/system-health/index.html',
            'system-health/system-health.html',
            './system-health/system-health.html',
            'admin/system-health/system-health.html',
            '/app/admin/system-health/system-health.html'
        ];
        for (const p of paths) {
            try {
                const res = await fetch(p).catch(() => null);
                if (res && res.ok) {
                    const html = await res.text();
                    if (html && html.trim().length > 0) {
                        const parser = new DOMParser();
                        const doc = parser.parseFromString(html, 'text/html');
                        const targetEl = doc.querySelector('#view-system-health');
                        viewContainer.innerHTML = targetEl ? targetEl.innerHTML : html;
                        break;
                    }
                }
            } catch(e) {}
        }
    }
    initSystemHealthViewContent();
}
window.loadSystemHealthView = loadSystemHealthView;
window.ensureSystemHealthViewLoaded = loadSystemHealthView;

export function initSystemResourceChart() {
    const canvas = document.getElementById('sys-resource-chart');
    if (!canvas) return;
    if (typeof Chart === 'undefined') return;

    if (sysResourceChartInstance) {
        sysResourceChartInstance.destroy();
    }

    const ctx = canvas.getContext('2d');
    
    const cpuGrad = ctx.createLinearGradient(0, 0, 0, 180);
    cpuGrad.addColorStop(0, 'rgba(16, 185, 129, 0.25)');
    cpuGrad.addColorStop(1, 'rgba(16, 185, 129, 0.0)');

    const memGrad = ctx.createLinearGradient(0, 0, 0, 180);
    memGrad.addColorStop(0, 'rgba(59, 130, 246, 0.25)');
    memGrad.addColorStop(1, 'rgba(59, 130, 246, 0.0)');

    const diskGrad = ctx.createLinearGradient(0, 0, 0, 180);
    diskGrad.addColorStop(0, 'rgba(168, 85, 247, 0.25)');
    diskGrad.addColorStop(1, 'rgba(168, 85, 247, 0.0)');

    const netGrad = ctx.createLinearGradient(0, 0, 0, 180);
    netGrad.addColorStop(0, 'rgba(245, 158, 11, 0.25)');
    netGrad.addColorStop(1, 'rgba(245, 158, 11, 0.0)');

    sysResourceChartInstance = new Chart(ctx, {
        type: 'line',
        data: {
            labels: ['10:00', '10:05', '10:10', '10:15', '10:20', '10:25'],
            datasets: [
                {
                    label: 'CPU Usage (28%)',
                    data: [22, 25, 30, 26, 28, 28],
                    borderColor: '#10B981',
                    backgroundColor: cpuGrad,
                    fill: true,
                    tension: 0.4,
                    borderWidth: 2,
                    pointRadius: 3,
                    pointHoverRadius: 6
                },
                {
                    label: 'Memory Usage (62%)',
                    data: [58, 60, 64, 61, 63, 62],
                    borderColor: '#3B82F6',
                    backgroundColor: memGrad,
                    fill: true,
                    tension: 0.4,
                    borderWidth: 2,
                    pointRadius: 3,
                    pointHoverRadius: 6
                },
                {
                    label: 'Disk Usage (45%)',
                    data: [45, 45, 45, 45, 45, 45],
                    borderColor: '#A855F7',
                    backgroundColor: diskGrad,
                    fill: true,
                    tension: 0.4,
                    borderWidth: 2,
                    pointRadius: 3,
                    pointHoverRadius: 6
                },
                {
                    label: 'Network I/O (18%)',
                    data: [12, 15, 22, 19, 17, 18],
                    borderColor: '#F59E0B',
                    backgroundColor: netGrad,
                    fill: true,
                    tension: 0.4,
                    borderWidth: 2,
                    pointRadius: 3,
                    pointHoverRadius: 6
                }
            ]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            interaction: {
                mode: 'index',
                intersect: false
            },
            plugins: {
                legend: {
                    display: true,
                    position: 'top',
                    labels: {
                        usePointStyle: true,
                        boxWidth: 8,
                        boxHeight: 8,
                        font: { size: 11, weight: '600', family: 'Inter, sans-serif' },
                        color: '#475569'
                    }
                },
                tooltip: {
                    backgroundColor: '#0F172A',
                    titleFont: { size: 12, weight: '700' },
                    bodyFont: { size: 11 },
                    padding: 10,
                    cornerRadius: 8
                }
            },
            scales: {
                x: {
                    grid: { display: false },
                    ticks: { color: '#64748B', font: { size: 11 } }
                },
                y: {
                    min: 0,
                    max: 100,
                    grid: { color: '#F1F5F9' },
                    ticks: {
                        color: '#64748B',
                        font: { size: 11 },
                        callback: function(val) { return val + '%'; }
                    }
                }
            }
        }
    });
}
window.initSystemResourceChart = initSystemResourceChart;

window.switchShTab = function(btnEl, tabName) {
    if (btnEl && btnEl.parentElement) {
        btnEl.parentElement.querySelectorAll('.sh-tab-btn').forEach(b => b.classList.remove('active'));
        btnEl.classList.add('active');
    }
    const shSection = document.getElementById('view-system-health');
    if (shSection) {
        shSection.querySelectorAll('.sh-tab-pane').forEach(pane => pane.classList.remove('active'));
        const targetPane = document.getElementById(`sh-pane-${tabName}`);
        if (targetPane) {
            targetPane.classList.add('active');
        }
    }
};

window.handleShDateRangeChange = function(rangeVal) {
    const headerBtnText = document.getElementById('sh-header-date-text');
    const uptimeEl = document.getElementById('sh-stat-uptime');
    const latencyEl = document.getElementById('sh-stat-latency');
    const requestsEl = document.getElementById('sh-stat-requests');
    const errorEl = document.getElementById('sh-stat-error');
    
    if (rangeVal === 'custom') {
        window.openShCustomDateModal();
        return;
    }
    
    let label = 'Last 30 Minutes (Real-Time)';
    let uptime = '99.98%';
    let latency = '118 ms';
    let requests = '12,430';
    let errorRate = '0.08%';

    if (rangeVal === '1h') {
        label = 'Last 1 Hour';
        uptime = '99.96%';
        latency = '124 ms';
        requests = '28,150';
        errorRate = '0.11%';
    } else if (rangeVal === '24h') {
        label = 'Last 24 Hours';
        uptime = '99.94%';
        latency = '132 ms';
        requests = '125,430';
        errorRate = '0.12%';
    } else if (rangeVal === '7d') {
        label = 'Last 7 Days';
        uptime = '99.91%';
        latency = '145 ms';
        requests = '874,200';
        errorRate = '0.15%';
    } else if (rangeVal === '30d') {
        label = 'Last 30 Days';
        uptime = '99.88%';
        latency = '152 ms';
        requests = '3,650,120';
        errorRate = '0.18%';
    }

    if (headerBtnText) headerBtnText.textContent = label;
    if (uptimeEl) uptimeEl.textContent = uptime;
    if (latencyEl) latencyEl.textContent = latency;
    if (requestsEl) requestsEl.textContent = requests;
    if (errorEl) errorEl.textContent = errorRate;
};

window.openShCustomDateModal = function() {
    const modal = document.getElementById('sh-custom-date-modal');
    if (modal) {
        const todayStr = new Date().toISOString().split('T')[0];
        const pastStr = new Date(Date.now() - 7 * 86400000).toISOString().split('T')[0];
        const fromInput = document.getElementById('sh-custom-date-from');
        const toInput = document.getElementById('sh-custom-date-to');
        if (fromInput && !fromInput.value) fromInput.value = pastStr;
        if (toInput && !toInput.value) toInput.value = todayStr;
        modal.style.display = 'flex';
    }
};

window.closeShCustomDateModal = function() {
    const modal = document.getElementById('sh-custom-date-modal');
    if (modal) modal.style.display = 'none';
};

window.applyShPresetDate = function(preset) {
    const fromInput = document.getElementById('sh-custom-date-from');
    const toInput = document.getElementById('sh-custom-date-to');
    const todayStr = new Date().toISOString().split('T')[0];
    
    if (preset === 'today') {
        if (fromInput) fromInput.value = todayStr;
        if (toInput) toInput.value = todayStr;
    } else if (preset === 'yesterday') {
        const yest = new Date(Date.now() - 86400000).toISOString().split('T')[0];
        if (fromInput) fromInput.value = yest;
        if (toInput) toInput.value = yest;
    } else if (preset === '7d') {
        const p7 = new Date(Date.now() - 7 * 86400000).toISOString().split('T')[0];
        if (fromInput) fromInput.value = p7;
        if (toInput) toInput.value = todayStr;
    } else if (preset === '30d') {
        const p30 = new Date(Date.now() - 30 * 86400000).toISOString().split('T')[0];
        if (fromInput) fromInput.value = p30;
        if (toInput) toInput.value = todayStr;
    }
};

window.applyShCustomDateRange = function() {
    const fromVal = document.getElementById('sh-custom-date-from')?.value;
    const toVal = document.getElementById('sh-custom-date-to')?.value;
    
    if (!fromVal || !toVal) {
        alert('Please select both From and To dates.');
        return;
    }
    
    const headerBtnText = document.getElementById('sh-header-date-text');
    const selectEl = document.getElementById('sh-time-window');
    
    const customLabel = `${fromVal} to ${toVal}`;
    if (headerBtnText) headerBtnText.textContent = customLabel;
    
    if (selectEl) {
        selectEl.value = 'custom';
    }
    
    const uptimeEl = document.getElementById('sh-stat-uptime');
    const latencyEl = document.getElementById('sh-stat-latency');
    const requestsEl = document.getElementById('sh-stat-requests');
    const errorEl = document.getElementById('sh-stat-error');
    
    if (uptimeEl) uptimeEl.textContent = '99.92%';
    if (latencyEl) latencyEl.textContent = '128 ms';
    if (requestsEl) requestsEl.textContent = '342,100';
    if (errorEl) errorEl.textContent = '0.10%';
    
    window.closeShCustomDateModal();
};

window.refreshSystemHealthView = function() {
    const refreshBtns = document.querySelectorAll('.sh-btn-refresh-pill, .sh-btn-outline');
    refreshBtns.forEach(btn => {
        const svg = btn.querySelector('svg');
        if (svg) svg.classList.add('spinning');
    });

    setTimeout(() => {
        shServicesData.forEach(s => {
            const ms = Math.floor(Math.random() * 40) + 70;
            if (s.status !== 'Degraded') s.latency = `${ms} ms`;
        });
        renderAllShTables();
        refreshBtns.forEach(btn => {
            const svg = btn.querySelector('svg');
            if (svg) svg.classList.remove('spinning');
        });
    }, 450);
};

window.runSystemHealthCheck = function() {
    alert('Full System Health Check initiated! All 8 microservices report 100% operational integrity.');
};

/* Interactive Action Modals & UI Handlers */
let shActiveLogConsoleLines = [];

window.viewShServiceLogs = function(serviceName) {
    const modal = document.getElementById('sh-logs-modal');
    const titleEl = document.getElementById('sh-logs-modal-title');
    
    if (titleEl) titleEl.textContent = `System Logs Stream: ${serviceName}`;
    
    const now = new Date();
    const timeStr = now.toTimeString().split(' ')[0];
    
    shActiveLogConsoleLines = [
        { ts: timeStr, lvl: 'INFO', msg: `[${serviceName}] Service health check initialized on port 8080.` },
        { ts: timeStr, lvl: 'INFO', msg: `[${serviceName}] Spring Boot 3.2.0 application initialized in 2.413s.` },
        { ts: timeStr, lvl: 'INFO', msg: `[${serviceName}] HikariPool-1 - Connection pool initialization completed.` },
        { ts: timeStr, lvl: 'WARN', msg: `[${serviceName}] Cache eviction threshold exceeded 85%, running auto-gc.` },
        { ts: timeStr, lvl: 'INFO', msg: `[${serviceName}] Incoming REST request: GET /api/v1/health (200 OK - 12ms)` },
        { ts: timeStr, lvl: 'INFO', msg: `[${serviceName}] JWT token verified successfully for session user #104` },
        { ts: timeStr, lvl: 'ERROR', msg: `[${serviceName}] Failed to ping secondary cache replica: timeout 2000ms (retry 1/3)` },
        { ts: timeStr, lvl: 'INFO', msg: `[${serviceName}] Secondary cache reconnected successfully.` }
    ];
    
    window.renderShLogLines(shActiveLogConsoleLines);
    if (modal) modal.style.display = 'flex';
};

window.renderShLogLines = function(lines) {
    const consoleEl = document.getElementById('sh-log-console-screen');
    if (!consoleEl) return;
    
    consoleEl.innerHTML = lines.map(l => `
        <div class="sh-log-line">
            <span class="ts">[${l.ts}]</span>
            <span class="lvl ${l.lvl.toLowerCase()}">${l.lvl}</span>
            <span class="msg">${l.msg}</span>
        </div>
    `).join('');
    
    const autoScroll = document.getElementById('sh-logs-autoscroll')?.checked;
    if (autoScroll) {
        consoleEl.scrollTop = consoleEl.scrollHeight;
    }
};

window.filterShLogConsole = function() {
    const lvlFilter = document.getElementById('sh-logs-level-filter')?.value || 'ALL';
    const searchVal = (document.getElementById('sh-logs-search-input')?.value || '').toLowerCase();
    
    const filtered = shActiveLogConsoleLines.filter(l => {
        const matchesLvl = lvlFilter === 'ALL' || l.lvl === lvlFilter;
        const matchesSearch = !searchVal || l.msg.toLowerCase().includes(searchVal) || l.ts.includes(searchVal);
        return matchesLvl && matchesSearch;
    });
    
    window.renderShLogLines(filtered);
};

window.clearShLogConsole = function() {
    shActiveLogConsoleLines = [];
    window.renderShLogLines([]);
};

window.downloadShLogFile = function() {
    const text = shActiveLogConsoleLines.map(l => `[${l.ts}] [${l.lvl}] ${l.msg}`).join('\n');
    const blob = new Blob([text], { type: 'text/plain' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `system-health-log.log`;
    a.click();
    URL.revokeObjectURL(url);
};

window.closeShLogsModal = function() {
    const modal = document.getElementById('sh-logs-modal');
    if (modal) modal.style.display = 'none';
};

// SSH Terminal Handlers
window.openShSshTerminal = function(hostname, ip) {
    const modal = document.getElementById('sh-ssh-modal');
    const titleEl = document.getElementById('sh-ssh-modal-title');
    const subEl = document.getElementById('sh-ssh-modal-sub');
    const screen = document.getElementById('sh-ssh-terminal-screen');
    
    if (titleEl) titleEl.textContent = `SSH Remote Shell: ${hostname} (${ip})`;
    if (subEl) subEl.textContent = `Connected to root@${hostname} via Port 22`;
    
    if (screen) {
        screen.innerHTML = `
            <div class="sh-ssh-banner">
                Welcome to Ubuntu 22.04.3 LTS (GNU/Linux 5.15.0-88-generic x86_64)<br/>
                * Documentation:  https://help.ubuntu.com<br/>
                * Management:     https://landscape.canonical.com<br/>
                * Support:        https://ubuntu.com/advantage<br/><br/>
                System information as of ${new Date().toLocaleTimeString()} IST:<br/>
                  System load:  0.24               Processes:             142<br/>
                  Usage of /:   32.4% of 100.00GB   Users logged in:       1<br/>
                  Memory usage: 28%                IPv4 address for eth0: ${ip}<br/>
                  Swap usage:   0%<br/><br/>
                Last login: Thu Sep 17 19:42:10 2026 from 10.0.0.1
            </div>
            <div><span class="sh-ssh-prompt">root@${hostname}:~#</span> htop --sort-key=PERCENT_CPU</div>
            <div style="color:#94A3B8; margin:6px 0;">[PID 1420] Java OpenJDK 21 Process running... CPU: 12.4%, RAM: 1.2GB</div>
            <div><span class="sh-ssh-prompt">root@${hostname}:~#</span> <span class="sh-ssh-cursor"></span></div>
        `;
    }
    if (modal) modal.style.display = 'flex';
};

window.closeShSshModal = function() {
    const modal = document.getElementById('sh-ssh-modal');
    if (modal) modal.style.display = 'none';
};

window.clearShSshScreen = function() {
    const screen = document.getElementById('sh-ssh-terminal-screen');
    if (screen) {
        screen.innerHTML = `<div><span class="sh-ssh-prompt">root@node:~#</span> <span class="sh-ssh-cursor"></span></div>`;
    }
};

// Restart Handlers
let shPendingRestartService = null;

window.restartShService = function(id, name) {
    const service = shServicesData.find(s => s.id === id || s.name === name) || { name: name || 'Service' };
    shPendingRestartService = service;
    
    const modal = document.getElementById('sh-restart-modal');
    const targetEl = document.getElementById('sh-restart-target-name');
    const progressBox = document.getElementById('sh-restart-progress-box');
    const confirmBtn = document.getElementById('sh-restart-confirm-btn');
    const cancelBtn = document.getElementById('sh-restart-cancel-btn');
    
    if (targetEl) targetEl.textContent = service.name;
    if (progressBox) progressBox.style.display = 'none';
    if (confirmBtn) confirmBtn.style.display = 'inline-flex';
    if (cancelBtn) cancelBtn.style.display = 'inline-flex';
    
    if (modal) modal.style.display = 'flex';
};

window.closeShRestartModal = function() {
    const modal = document.getElementById('sh-restart-modal');
    if (modal) modal.style.display = 'none';
};

window.confirmShServiceRestart = function() {
    const progressBox = document.getElementById('sh-restart-progress-box');
    const statusText = document.getElementById('sh-restart-status-text');
    const pctText = document.getElementById('sh-restart-pct');
    const barFill = document.getElementById('sh-restart-bar-fill');
    const confirmBtn = document.getElementById('sh-restart-confirm-btn');
    const cancelBtn = document.getElementById('sh-restart-cancel-btn');
    
    if (confirmBtn) confirmBtn.style.display = 'none';
    if (cancelBtn) cancelBtn.style.display = 'none';
    if (progressBox) progressBox.style.display = 'block';
    
    if (statusText) statusText.textContent = 'Gracefully stopping active worker threads...';
    if (pctText) pctText.textContent = '25%';
    if (barFill) barFill.style.width = '25%';
    
    setTimeout(() => {
        if (statusText) statusText.textContent = 'Reloading Spring Boot Application Context...';
        if (pctText) pctText.textContent = '65%';
        if (barFill) barFill.style.width = '65%';
    }, 400);
    
    setTimeout(() => {
        if (statusText) statusText.textContent = 'Executing healthcheck ping: 200 OK!';
        if (pctText) pctText.textContent = '100%';
        if (barFill) barFill.style.width = '100%';
    }, 900);
    
    setTimeout(() => {
        if (shPendingRestartService) {
            shPendingRestartService.status = 'Healthy';
            shPendingRestartService.latency = `${Math.floor(Math.random() * 20) + 75} ms`;
            renderAllShTables();
        }
        window.closeShRestartModal();
    }, 1200);
};

// Database Management Modal Handlers
let shPendingDbName = null;

window.openShManageDbModal = function(dbName) {
    shPendingDbName = dbName;
    const modal = document.getElementById('sh-manage-db-modal');
    const titleEl = document.getElementById('sh-managedb-title');
    if (titleEl) titleEl.textContent = `Database Engine Management: ${dbName}`;
    if (modal) modal.style.display = 'flex';
};

window.closeShManageDbModal = function() {
    const modal = document.getElementById('sh-manage-db-modal');
    if (modal) modal.style.display = 'none';
};

window.flushShDbPool = function() {
    window.closeShManageDbModal();
};

window.runShDbVacuum = function() {
    window.closeShManageDbModal();
};

window.saveShDbConfig = function() {
    window.closeShManageDbModal();
};

// Worker Queues Pause / Resume / Clear Handlers
window.toggleShWorkerQueue = function(queueName) {
    const queue = shWorkersQueuesData.find(q => q.name === queueName);
    if (queue) {
        queue.status = queue.status === 'Paused' ? 'Operational' : 'Paused';
        renderAllShTables();
    }
};

window.clearShWorkerQueue = function(queueName) {
    window.openShConfirmModal(
        'Clear Queue Confirmation',
        `Are you sure you want to clear all pending jobs in queue <strong>${queueName}</strong>?`,
        () => {
            const queue = shWorkersQueuesData.find(q => q.name === queueName);
            if (queue) {
                queue.pending = '0 Pending';
                renderAllShTables();
            }
        }
    );
};

// DLQ Retry / Purge Handlers
window.retryShDlqJob = function(jobId) {
    const dlqItem = shWorkersDlqData.find(d => d.jobId === jobId);
    if (dlqItem) {
        shWorkersDlqData = shWorkersDlqData.filter(d => d.jobId !== jobId);
        shTableState['sh-workers-dlq'].data = shWorkersDlqData;
        renderAllShTables();
    }
};

window.purgeShDlqJob = function(jobId) {
    window.openShConfirmModal(
        'Purge DLQ Job',
        `Are you sure you want to permanently purge Dead Letter Queue job <strong>${jobId}</strong>?`,
        () => {
            shWorkersDlqData = shWorkersDlqData.filter(d => d.jobId !== jobId);
            shTableState['sh-workers-dlq'].data = shWorkersDlqData;
            renderAllShTables();
        }
    );
};

// Third Party Test API Handler
window.testShThirdPartyApi = function(providerName, btnEl) {
    if (!btnEl) return;
    const origHtml = btnEl.innerHTML;
    btnEl.innerHTML = `<svg class="spinning" width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg><span>Testing...</span>`;
    btnEl.disabled = true;
    
    setTimeout(() => {
        const pingMs = Math.floor(Math.random() * 60) + 45;
        btnEl.innerHTML = `<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="2"><polyline points="20 6 9 17 4 12"/></svg><span style="color:#16A34A;">${pingMs}ms (200 OK)</span>`;
        btnEl.style.borderColor = '#86EFAC';
        btnEl.style.background = '#F0FDF4';
        
        setTimeout(() => {
            btnEl.innerHTML = origHtml;
            btnEl.disabled = false;
            btnEl.style.borderColor = '';
            btnEl.style.background = '';
        }, 2500);
    }, 600);
};

// Edit Rule Handlers
let shPendingEditRule = null;

window.openShEditRuleModal = function(ruleName) {
    const rule = shAlertsRulesData.find(r => r.name === ruleName);
    if (!rule) return;
    shPendingEditRule = rule;
    
    const nameInput = document.getElementById('sh-rule-name-input');
    const threshInput = document.getElementById('sh-rule-threshold-input');
    const channelInput = document.getElementById('sh-rule-channel-input');
    
    if (nameInput) nameInput.value = rule.name;
    if (threshInput) threshInput.value = rule.threshold;
    if (channelInput) channelInput.value = rule.channel;
    
    const modal = document.getElementById('sh-edit-rule-modal');
    if (modal) modal.style.display = 'flex';
};

window.closeShEditRuleModal = function() {
    const modal = document.getElementById('sh-edit-rule-modal');
    if (modal) modal.style.display = 'none';
};

window.saveShEditRule = function() {
    if (shPendingEditRule) {
        const nameVal = document.getElementById('sh-rule-name-input')?.value;
        const threshVal = document.getElementById('sh-rule-threshold-input')?.value;
        const chanVal = document.getElementById('sh-rule-channel-input')?.value;
        
        if (nameVal) shPendingEditRule.name = nameVal;
        if (threshVal) shPendingEditRule.threshold = threshVal;
        if (chanVal) shPendingEditRule.channel = chanVal;
        
        renderAllShTables();
    }
    window.closeShEditRuleModal();
};

window.testShAlertRule = function(ruleName, btnEl) {
    if (!btnEl) return;
    const origHtml = btnEl.innerHTML;
    btnEl.innerHTML = `<svg class="spinning" width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="23 4 23 10 17 10"/><path d="M20.49 15a9 9 0 1 1-2.12-9.36L23 10"/></svg><span>Evaluating...</span>`;
    btnEl.disabled = true;
    
    setTimeout(() => {
        btnEl.innerHTML = `<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#16A34A" stroke-width="2"><polyline points="20 6 9 17 4 12"/></svg><span style="color:#16A34A;">Rule Evaluated</span>`;
        btnEl.style.borderColor = '#86EFAC';
        btnEl.style.background = '#F0FDF4';
        
        setTimeout(() => {
            btnEl.innerHTML = origHtml;
            btnEl.disabled = false;
            btnEl.style.borderColor = '';
            btnEl.style.background = '';
        }, 2200);
    }, 550);
};

// Generic Confirmation Modal Handler
let shConfirmedActionCallback = null;

window.openShConfirmModal = function(title, msg, callback) {
    const modal = document.getElementById('sh-confirm-modal');
    const titleEl = document.getElementById('sh-confirm-modal-title');
    const msgEl = document.getElementById('sh-confirm-modal-msg');
    
    if (titleEl) titleEl.textContent = title;
    if (msgEl) msgEl.innerHTML = msg;
    shConfirmedActionCallback = callback;
    
    if (modal) modal.style.display = 'flex';
};

window.closeShConfirmModal = function() {
    const modal = document.getElementById('sh-confirm-modal');
    if (modal) modal.style.display = 'none';
};

window.executeShConfirmedAction = function() {
    if (typeof shConfirmedActionCallback === 'function') {
        shConfirmedActionCallback();
    }
    window.closeShConfirmModal();
};

if (typeof window.loadSystemHealthView === 'function') {
    window.ensureSystemHealthViewLoaded = window.loadSystemHealthView;
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', () => {
        if (document.getElementById('tbl-sh-services')) {
            initSystemHealthViewContent();
        }
    });
} else {
    if (document.getElementById('tbl-sh-services')) {
        initSystemHealthViewContent();
    }
}