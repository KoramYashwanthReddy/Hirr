/**
 * UI controller for HirrApp Distributed Tracing & Centralized Logging (Module 106).
 */
document.addEventListener('DOMContentLoaded', () => {
    // Tab switching
    const tabButtons = document.querySelectorAll('.tab-link');
    const tabPanels = document.querySelectorAll('.obs-tab-panel');

    tabButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            tabButtons.forEach(b => b.classList.remove('active'));
            tabPanels.forEach(p => p.classList.remove('active'));

            btn.classList.add('active');
            const target = btn.getAttribute('data-tab');
            const panel = document.getElementById(target);
            if (panel) panel.classList.add('active');
        });
    });

    // Elements
    const kpiTracingStatus = document.getElementById('kpiTracingStatus');
    const kpiSampleRate = document.getElementById('kpiSampleRate');
    const kpiExporterType = document.getElementById('kpiExporterType');
    const kpiSpansCount = document.getElementById('kpiSpansCount');
    const kpiLogOverrides = document.getElementById('kpiLogOverrides');
    const systemHealthBadge = document.getElementById('systemHealthBadge');

    const tracesTableBody = document.getElementById('tracesTableBody');
    const btnApplyFilter = document.getElementById('btnApplyFilter');
    const btnResetFilter = document.getElementById('btnResetFilter');
    const btnRefresh = document.getElementById('btnRefresh');

    const filterTraceId = document.getElementById('filterTraceId');
    const filterSpanName = document.getElementById('filterSpanName');
    const filterSpanStatus = document.getElementById('filterSpanStatus');
    const filterMinDuration = document.getElementById('filterMinDuration');

    // Correlation elements
    const correlationInput = document.getElementById('correlationInput');
    const btnLookupCorrelation = document.getElementById('btnLookupCorrelation');
    const correlationResultContainer = document.getElementById('correlationResultContainer');
    const corrRootName = document.getElementById('corrRootName');
    const corrMeta = document.getElementById('corrMeta');
    const corrStatusPill = document.getElementById('corrStatusPill');
    const corrDuration = document.getElementById('corrDuration');
    const corrSpansTableBody = document.getElementById('corrSpansTableBody');
    const corrLogTerminal = document.getElementById('corrLogTerminal');

    // Redaction elements
    const redactionInput = document.getElementById('redactionInput');
    const btnTestRedaction = document.getElementById('btnTestRedaction');
    const btnLoadRedactionSample = document.getElementById('btnLoadRedactionSample');
    const redactionOutput = document.getElementById('redactionOutput');
    const redactionDetectionBanner = document.getElementById('redactionDetectionBanner');

    // Config elements
    const logConfigTableBody = document.getElementById('logConfigTableBody');
    const logLevelForm = document.getElementById('logLevelForm');
    const inputLoggerName = document.getElementById('inputLoggerName');
    const selectLogLevel = document.getElementById('selectLogLevel');
    const inputLogReason = document.getElementById('inputLogReason');

    // Modals
    const waterfallModal = document.getElementById('waterfallModal');
    const btnWaterfallModalClose = document.getElementById('btnWaterfallModalClose');
    const modalTraceTitle = document.getElementById('modalTraceTitle');
    const modalTraceSubtitle = document.getElementById('modalTraceSubtitle');
    const waterfallBars = document.getElementById('waterfallBars');

    const simulateModal = document.getElementById('simulateModal');
    const btnSimulateModalOpen = document.getElementById('btnSimulateModalOpen');
    const btnSimulateModalClose = document.getElementById('btnSimulateModalClose');
    const btnCancelSimulate = document.getElementById('btnCancelSimulate');
    const simulateForm = document.getElementById('simulateForm');
    const simulateScenario = document.getElementById('simulateScenario');
    const simulateCustomCid = document.getElementById('simulateCustomCid');

    // Initial Load
    loadTelemetryConfig();
    loadTraces();

    btnRefresh.addEventListener('click', () => {
        loadTelemetryConfig();
        loadTraces();
    });

    // Load Telemetry Configuration
    async function loadTelemetryConfig() {
        try {
            const config = await ObservabilityApi.getConfig();
            if (config) {
                kpiTracingStatus.textContent = config.tracingEnabled ? 'ENABLED' : 'DISABLED';
                kpiSampleRate.textContent = `${Math.round(config.sampleRate * 100)}%`;
                kpiExporterType.textContent = config.exporterType || 'In-Memory';
                kpiSpansCount.textContent = `Spans: ${config.inMemorySpansCount} / ${config.inMemoryCapacity}`;

                const overrides = Object.keys(config.activeLogLevels || {});
                kpiLogOverrides.textContent = overrides.length;

                renderLogConfigTable(config.activeLogLevels);
            }
        } catch (e) {
            console.error('Failed to load telemetry config:', e);
        }
    }

    function renderLogConfigTable(activeLevels) {
        logConfigTableBody.innerHTML = '';
        if (!activeLevels || Object.keys(activeLevels).length === 0) {
            logConfigTableBody.innerHTML = '<tr><td colspan="2" class="text-center text-muted">No custom overrides</td></tr>';
            return;
        }

        Object.entries(activeLevels).forEach(([logger, level]) => {
            const tr = document.createElement('tr');
            tr.innerHTML = `
                <td class="font-mono">${escapeHtml(logger)}</td>
                <td><span class="status-pill ${level === 'DEBUG' || level === 'TRACE' ? 'status-live' : 'status-ok'}">${escapeHtml(level)}</span></td>
            `;
            logConfigTableBody.appendChild(tr);
        });
    }

    // Load Traces
    async function loadTraces() {
        tracesTableBody.innerHTML = '<tr><td colspan="8" class="text-center text-muted">Fetching recent traces...</td></tr>';
        try {
            const params = {
                traceId: filterTraceId.value.trim() || undefined,
                name: filterSpanName.value.trim() || undefined,
                status: filterSpanStatus.value || undefined,
                minDurationMs: filterMinDuration.value ? parseInt(filterMinDuration.value) : undefined
            };

            const traces = await ObservabilityApi.getTraces(params);
            renderTracesTable(traces);
        } catch (e) {
            tracesTableBody.innerHTML = `<tr><td colspan="8" class="text-center text-muted" style="color: #ef4444;">Failed to load traces: ${escapeHtml(e.message)}</td></tr>`;
        }
    }

    function renderTracesTable(traces) {
        tracesTableBody.innerHTML = '';
        if (!traces || traces.length === 0) {
            tracesTableBody.innerHTML = '<tr><td colspan="8" class="text-center text-muted">No matching traces found</td></tr>';
            return;
        }

        traces.forEach(span => {
            const tr = document.createElement('tr');
            const isError = span.status === 'ERROR';
            tr.innerHTML = `
                <td class="font-mono"><a href="javascript:void(0)" class="trace-link" data-trace-id="${escapeHtml(span.traceId)}">${escapeHtml(span.traceId.substring(0, 12))}...</a></td>
                <td class="font-mono">${escapeHtml(span.spanId)}</td>
                <td><strong>${escapeHtml(span.name)}</strong></td>
                <td><span class="badge">${escapeHtml(span.kind)}</span></td>
                <td><span class="status-pill ${isError ? 'status-error' : 'status-ok'}">${escapeHtml(span.status)}</span></td>
                <td>${span.durationMs}ms</td>
                <td class="text-muted">${formatTime(span.startTime)}</td>
                <td>
                    <button class="btn btn-secondary btn-sm btn-waterfall" data-trace-id="${escapeHtml(span.traceId)}">Waterfall</button>
                </td>
            `;
            tracesTableBody.appendChild(tr);
        });

        // Attach waterfall listeners
        document.querySelectorAll('.btn-waterfall, .trace-link').forEach(elem => {
            elem.addEventListener('click', (e) => {
                const traceId = e.currentTarget.getAttribute('data-trace-id');
                if (traceId) openWaterfallModal(traceId);
            });
        });
    }

    // Filters
    btnApplyFilter.addEventListener('click', loadTraces);
    btnResetFilter.addEventListener('click', () => {
        filterTraceId.value = '';
        filterSpanName.value = '';
        filterSpanStatus.value = '';
        filterMinDuration.value = '';
        loadTraces();
    });

    // Waterfall Modal
    async function openWaterfallModal(traceId) {
        modalTraceTitle.textContent = 'Trace Waterfall Details';
        modalTraceSubtitle.textContent = `Trace ID: ${traceId}`;
        waterfallBars.innerHTML = '<p class="text-muted">Loading trace waterfall...</p>';
        waterfallModal.style.display = 'flex';

        try {
            const detail = await ObservabilityApi.getTraceDetail(traceId);
            renderWaterfall(detail);
        } catch (e) {
            waterfallBars.innerHTML = `<p style="color: #ef4444;">Failed to load trace detail: ${escapeHtml(e.message)}</p>`;
        }
    }

    function renderWaterfall(detail) {
        waterfallBars.innerHTML = '';
        if (!detail || !detail.spans || detail.spans.length === 0) {
            waterfallBars.innerHTML = '<p class="text-muted">No span data available for this trace.</p>';
            return;
        }

        const maxDuration = Math.max(...detail.spans.map(s => s.durationMs), 1);

        detail.spans.forEach(s => {
            const pct = Math.max(Math.round((s.durationMs / maxDuration) * 100), 10);
            const isError = s.status === 'ERROR';

            const row = document.createElement('div');
            row.className = 'waterfall-row';
            row.innerHTML = `
                <div class="waterfall-meta">
                    <span><strong>${escapeHtml(s.name)}</strong> (${s.kind})</span>
                    <span>${s.durationMs}ms &bull; <span class="${isError ? 'text-danger' : 'text-success'}">${s.status}</span></span>
                </div>
                <div class="waterfall-bar-track">
                    <div class="waterfall-bar-fill ${isError ? 'waterfall-bar-error' : ''}" style="width: ${pct}%;">
                        ${s.durationMs}ms
                    </div>
                </div>
            `;
            waterfallBars.appendChild(row);
        });
    }

    btnWaterfallModalClose.addEventListener('click', () => {
        waterfallModal.style.display = 'none';
    });

    // Correlation Investigation
    btnLookupCorrelation.addEventListener('click', async () => {
        const id = correlationInput.value.trim();
        if (!id) return;

        try {
            const detail = await ObservabilityApi.getTraceDetail(id);
            if (detail) {
                corrRootName.textContent = detail.rootSpanName || 'Root Operation';
                corrMeta.textContent = `Trace ID: ${detail.traceId} • Correlation ID: ${detail.correlationId}`;
                corrStatusPill.textContent = detail.overallStatus;
                corrStatusPill.className = `status-pill ${detail.overallStatus === 'ERROR' ? 'status-error' : 'status-ok'}`;
                corrDuration.textContent = `Duration: ${detail.totalDurationMs}ms • Spans: ${detail.totalSpansCount}`;

                // Spans
                corrSpansTableBody.innerHTML = '';
                (detail.spans || []).forEach(s => {
                    const tr = document.createElement('tr');
                    tr.innerHTML = `
                        <td><strong>${escapeHtml(s.name)}</strong></td>
                        <td>${escapeHtml(s.kind)}</td>
                        <td><span class="status-pill ${s.status === 'ERROR' ? 'status-error' : 'status-ok'}">${escapeHtml(s.status)}</span></td>
                        <td>${s.durationMs}ms</td>
                        <td class="font-mono">${escapeHtml(s.parentSpanId || 'root')}</td>
                    `;
                    corrSpansTableBody.appendChild(tr);
                });

                // Logs
                corrLogTerminal.innerHTML = '';
                (detail.correlatedLogSummary || []).forEach(line => {
                    const div = document.createElement('div');
                    div.textContent = line;
                    corrLogTerminal.appendChild(div);
                });

                correlationResultContainer.style.display = 'block';
            }
        } catch (e) {
            alert('Failed to lookup correlation: ' + e.message);
        }
    });

    // Redaction Tester
    btnLoadRedactionSample.addEventListener('click', () => {
        redactionInput.value = JSON.stringify({
            username: "jdoe",
            password: "TopSecretPassword123!",
            authHeader: "Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.e30.signature",
            refreshToken: "rt_87a91bf920c812d8",
            apiKey: "ak_live_998877665544332211",
            creditCard: "4111111111111111",
            cvv: "987",
            otp: "654321",
            databaseUrl: "jdbc:postgresql://postgres.corp.internal:5432/hyrrapp_prod"
        }, null, 2);
    });

    btnTestRedaction.addEventListener('click', async () => {
        const text = redactionInput.value;
        if (!text) return;

        try {
            const res = await ObservabilityApi.testRedaction(text);
            redactionOutput.textContent = res.redactedText;
            if (res.secretsDetected) {
                redactionDetectionBanner.style.display = 'block';
                redactionDetectionBanner.className = 'alert-banner alert-success';
                redactionDetectionBanner.textContent = '✓ Sensitive credentials, tokens, and payment secrets were successfully detected and scrubbed!';
            } else {
                redactionDetectionBanner.style.display = 'block';
                redactionDetectionBanner.className = 'alert-banner';
                redactionDetectionBanner.style.background = '#1e293b';
                redactionDetectionBanner.textContent = 'ℹ No sensitive credentials detected in payload.';
            }
        } catch (e) {
            alert('Redaction test failed: ' + e.message);
        }
    });

    // Dynamic Log Level Update
    logLevelForm.addEventListener('submit', async (e) => {
        e.preventDefault();
        const payload = {
            loggerName: inputLoggerName.value.trim(),
            level: selectLogLevel.value,
            reason: inputLogReason.value.trim() || 'Operator troubleshooting'
        };

        try {
            const updated = await ObservabilityApi.updateLogLevel(payload);
            renderLogConfigTable(updated.activeLogLevels);
            alert(`Log level for [${payload.loggerName}] updated to [${payload.level}] successfully!`);
            inputLoggerName.value = '';
            inputLogReason.value = '';
        } catch (err) {
            alert('Failed to update log level: ' + err.message);
        }
    });

    // Simulate Trace Modal
    btnSimulateModalOpen.addEventListener('click', () => {
        simulateModal.style.display = 'flex';
    });

    const closeSimulateModal = () => {
        simulateModal.style.display = 'none';
    };

    btnSimulateModalClose.addEventListener('click', closeSimulateModal);
    btnCancelSimulate.addEventListener('click', closeSimulateModal);

    simulateForm.addEventListener('submit', async (e) => {
        e.preventDefault();
        const payload = {
            scenario: simulateScenario.value,
            customCorrelationId: simulateCustomCid.value.trim() || undefined,
            simulateChildSpans: true
        };

        try {
            const res = await ObservabilityApi.simulateTrace(payload);
            closeSimulateModal();
            loadTelemetryConfig();
            loadTraces();
            openWaterfallModal(res.traceId);
        } catch (err) {
            alert('Simulation failed: ' + err.message);
        }
    });

    function formatTime(iso) {
        if (!iso) return '-';
        try {
            const d = new Date(iso);
            return d.toLocaleTimeString();
        } catch {
            return iso;
        }
    }

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }
});

