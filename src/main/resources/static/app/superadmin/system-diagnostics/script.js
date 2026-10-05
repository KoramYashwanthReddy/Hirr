/**
 * HYRR Super Admin - System Diagnostics Script
 * Feature: static/app/superadmin/system-diagnostics/
 */
document.addEventListener('DOMContentLoaded', async () => {
    await loadDiagnostics();
    initDiagCharts();

    const btnRefresh = document.getElementById('btnRefreshDiag');
    if (btnRefresh) {
        btnRefresh.addEventListener('click', async () => {
            btnRefresh.classList.add('loading');
            await loadDiagnostics();
            setTimeout(() => btnRefresh.classList.remove('loading'), 500);
        });
    }
});

async function loadDiagnostics() {
    try {
        const data = await window.DiagnosticsAPI.fetchDiagnostics();
        if (!data) return;
    } catch (err) {
        console.error("Diagnostics load error:", err);
    }
}

function initDiagCharts() {
    // 1. CPU Usage Line Chart
    const ctxCpu = document.getElementById('chartCpuUsage');
    if (ctxCpu) {
        new Chart(ctxCpu, {
            type: 'line',
            data: {
                labels: ['00:00', '02:00', '04:00', '06:00', '08:00', '10:00', '12:00', '14:00', '16:00', '18:00', '20:00', '22:00'],
                datasets: [{
                    label: 'CPU %',
                    data: [25, 32, 28, 41, 30, 31, 35, 38, 45, 59, 32, 43],
                    borderColor: '#2563eb',
                    backgroundColor: 'rgba(37, 99, 235, 0.08)',
                    borderWidth: 2,
                    tension: 0.35,
                    fill: true,
                    pointRadius: 0
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: { legend: { display: false } },
                scales: {
                    x: { grid: { display: false }, ticks: { font: { family: 'Inter', size: 9 }, maxTicksLimit: 4 } },
                    y: { grid: { color: '#f1f5f9' }, ticks: { font: { family: 'Inter', size: 9 }, callback: v => v + '%' }, min: 0, max: 100 }
                }
            }
        });
    }

    // 2. Memory Usage Line Chart
    const ctxMem = document.getElementById('chartMemoryUsage');
    if (ctxMem) {
        new Chart(ctxMem, {
            type: 'line',
            data: {
                labels: ['00:00', '02:00', '04:00', '06:00', '08:00', '10:00', '12:00', '14:00', '16:00', '18:00', '20:00', '22:00'],
                datasets: [{
                    label: 'Memory %',
                    data: [38, 42, 39, 45, 41, 44, 40, 42, 39, 41, 43, 40],
                    borderColor: '#9333ea',
                    backgroundColor: 'rgba(147, 51, 234, 0.08)',
                    borderWidth: 2,
                    tension: 0.35,
                    fill: true,
                    pointRadius: 0
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: { legend: { display: false } },
                scales: {
                    x: { grid: { display: false }, ticks: { font: { family: 'Inter', size: 9 }, maxTicksLimit: 4 } },
                    y: { grid: { color: '#f1f5f9' }, ticks: { font: { family: 'Inter', size: 9 }, callback: v => v + '%' }, min: 0, max: 100 }
                }
            }
        });
    }

    // 3. Database Response Time Line Chart
    const ctxDb = document.getElementById('chartDbResponseTime');
    if (ctxDb) {
        new Chart(ctxDb, {
            type: 'line',
            data: {
                labels: ['00:00', '02:00', '04:00', '06:00', '08:00', '10:00', '12:00', '14:00', '16:00', '18:00', '20:00', '22:00'],
                datasets: [{
                    label: 'Response Time (ms)',
                    data: [42, 70, 38, 45, 78, 40, 52, 68, 85, 45, 69, 58],
                    borderColor: '#16a34a',
                    backgroundColor: 'rgba(22, 163, 74, 0.08)',
                    borderWidth: 2,
                    tension: 0.35,
                    fill: true,
                    pointRadius: 0
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: { legend: { display: false } },
                scales: {
                    x: { grid: { display: false }, ticks: { font: { family: 'Inter', size: 9 }, maxTicksLimit: 4 } },
                    y: { grid: { color: '#f1f5f9' }, ticks: { font: { family: 'Inter', size: 9 }, callback: v => v + 'ms' }, min: 0, max: 200 }
                }
            }
        });
    }
}
