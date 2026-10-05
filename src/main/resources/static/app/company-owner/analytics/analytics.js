// ==================================================
// COMPANY OWNER ANALYTICS JS (ANIMATED NATIVE CANVAS ENGINE)
// Location: company-owner/analytics/analytics.js
// ==================================================

import { analyticsApi } from './analytics.api.js';

let currentAnimFrame = null;
let activePeriod = '30d';

// ==================================================
// EASING FUNCTIONS
// ==================================================
function easeOutCubic(t) {
    return 1 - Math.pow(1 - t, 3);
}

function easeOutBack(t) {
    const c1 = 1.70158;
    const c3 = c1 + 1;
    return 1 + c3 * Math.pow(t - 1, 3) + c1 * Math.pow(t - 1, 2);
}

// ==================================================
// INITIALIZATION
// ==================================================
export async function initAnalytics() {
    setupEventListeners();
    animateHTMLBars();

    // Trigger initial animated render
    requestAnimationFrame(() => {
        setTimeout(() => {
            triggerChartAnimations(1.0);
        }, 30);
    });

    // Resize handling with ResizeObserver for instant responsive redraws
    const contentBody = document.querySelector('.co-content-body');
    if (contentBody && window.ResizeObserver) {
        let resizeTimer;
        const ro = new ResizeObserver(() => {
            clearTimeout(resizeTimer);
            resizeTimer = setTimeout(() => {
                renderAllChartsStatic(getPeriodMultiplier(activePeriod));
            }, 80);
        });
        ro.observe(contentBody);
    } else {
        window.addEventListener('resize', () => {
            renderAllChartsStatic(getPeriodMultiplier(activePeriod));
        });
    }

    await loadAnalytics('30d');
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initAnalytics);
} else {
    initAnalytics();
}

// ==================================================
// EVENT LISTENERS & PERIOD CONTROLS
// ==================================================
function setupEventListeners() {
    const periodBtns = document.querySelectorAll('.co-period-btn');
    periodBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            periodBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            const period = btn.getAttribute('data-period');
            activePeriod = period;
            updatePeriodData(period);
        });
    });

    const exportBtn = document.getElementById('co-btn-export-report');
    if (exportBtn) {
        exportBtn.addEventListener('click', () => {
            alert('Exporting analytics dossier report (PDF / CSV format)...');
        });
    }

    // Chart interactivity setup
    setupChartTooltips();
}

function getPeriodMultiplier(period) {
    const multMap = { '7d': 0.35, '30d': 1.0, '90d': 2.4, '1y': 8.5 };
    return multMap[period] || 1.0;
}

function updatePeriodData(period) {
    const rangeText = document.getElementById('co-date-range-text');
    const labelMap = {
        '7d':  'Feb 05, 2025 – Feb 12, 2025',
        '30d': 'Jan 13, 2025 – Feb 12, 2025',
        '90d': 'Nov 14, 2024 – Feb 12, 2025',
        '1y':  'Feb 12, 2024 – Feb 12, 2025'
    };
    if (rangeText) rangeText.textContent = labelMap[period] || labelMap['30d'];
    triggerChartAnimations(getPeriodMultiplier(period));
}

// ==================================================
// BULLETPROOF CANVAS SETUP (Never returns null or 0x0)
// ==================================================
function setupCanvas(canvas, defaultHeight = 240) {
    if (!canvas) return null;

    const container = canvas.parentElement;
    const dpr = window.devicePixelRatio || 1;

    let cssW = container ? container.clientWidth : 0;
    if (!cssW || cssW < 50) {
        cssW = canvas.getBoundingClientRect().width || 500;
    }
    let cssH = defaultHeight;
    if (container && container.clientHeight > 50) {
        cssH = container.clientHeight;
    }

    // Enforce safe non-zero bounds
    cssW = Math.max(Math.round(cssW), 280);
    cssH = Math.max(Math.round(cssH), 140);

    canvas.width  = cssW * dpr;
    canvas.height = cssH * dpr;
    canvas.style.width  = cssW + 'px';
    canvas.style.height = cssH + 'px';

    const ctx = canvas.getContext('2d');
    ctx.scale(dpr, dpr);
    return { ctx, width: cssW, height: cssH };
}

// ==================================================
// ANIMATION CONTROLLER
// ==================================================
function triggerChartAnimations(multiplier = 1.0) {
    if (currentAnimFrame) cancelAnimationFrame(currentAnimFrame);

    const startTime = performance.now();
    const duration = 750; // ms

    function animateFrame(now) {
        const elapsed = now - startTime;
        const rawProgress = Math.min(elapsed / duration, 1.0);
        const progress = easeOutCubic(rawProgress);

        renderApplicationsTrendChart(progress, multiplier);
        renderTimeToHireTrendChart(progress);
        renderSourceDonutChart(progress);
        renderExpDonutChart(progress);

        if (rawProgress < 1.0) {
            currentAnimFrame = requestAnimationFrame(animateFrame);
        } else {
            currentAnimFrame = null;
        }
    }

    currentAnimFrame = requestAnimationFrame(animateFrame);
}

function renderAllChartsStatic(multiplier = 1.0) {
    renderApplicationsTrendChart(1.0, multiplier);
    renderTimeToHireTrendChart(1.0);
    renderSourceDonutChart(1.0);
    renderExpDonutChart(1.0);
}

// ==================================================
// 1. APPLICATIONS TREND MULTI-LINE CHART (ANIMATED)
// ==================================================
function renderApplicationsTrendChart(progress = 1.0, multiplier = 1.0) {
    const canvas = document.getElementById('chart-applications-trend');
    const setup = setupCanvas(canvas, 240);
    if (!setup) return;

    const { ctx, width, height } = setup;
    const pad = { top: 22, right: 24, bottom: 36, left: 44 };
    const cW = width  - pad.left - pad.right;
    const cH = height - pad.top  - pad.bottom;

    ctx.clearRect(0, 0, width, height);

    const labels = ['Jan 13','Jan 17','Jan 21','Jan 25','Jan 29','Feb 02','Feb 06','Feb 10','Feb 12'];
    const rawDatasets = [
        { name: 'Applications', color: '#2563EB', data: [70, 88, 79, 74, 98, 88, 128, 110, 122] },
        { name: 'Screened',     color: '#7C3AED', data: [42, 58, 55, 48, 68, 60,  85,  74,  82] },
        { name: 'Interviewed',  color: '#0284C7', data: [32, 40, 35, 42, 50, 42,  58,  52,  60] },
        { name: 'Offers',       color: '#EA580C', data: [18, 28, 22, 20, 28, 24,  32,  30,  35] },
        { name: 'Hires',        color: '#059669', data: [ 8, 12, 10,  8, 12, 10,  14,  12,  16] }
    ];

    const datasets = rawDatasets.map(d => ({
        ...d,
        data: d.data.map(v => Math.round(v * multiplier))
    }));

    // Find max value safely
    const allVals = datasets.flatMap(d => d.data);
    const rawMax = Math.max(...allVals, 10);
    const maxVal = Math.ceil((rawMax * 1.15) / 20) * 20 || 100;

    // Grid lines & Y Axis Labels
    ctx.font = '500 10.5px Inter, sans-serif';
    ctx.fillStyle = '#94A3B8';
    ctx.textAlign = 'right';
    ctx.textBaseline = 'middle';
    const ySteps = 4;
    for (let i = 0; i <= ySteps; i++) {
        const val = Math.round((maxVal / ySteps) * i);
        const y   = pad.top + cH - (i / ySteps) * cH;
        ctx.fillText(val.toString(), pad.left - 8, y);
        ctx.strokeStyle = '#F1F5F9';
        ctx.lineWidth = 1;
        ctx.beginPath();
        ctx.moveTo(pad.left, y);
        ctx.lineTo(width - pad.right, y);
        ctx.stroke();
    }

    // X Axis Labels
    ctx.textAlign = 'center';
    ctx.textBaseline = 'alphabetic';
    const xStep = cW / (labels.length - 1);
    labels.forEach((label, i) => {
        const x = pad.left + i * xStep;
        ctx.fillText(label, x, height - 8);
    });

    // Draw Lines with Y-growth animation
    const baselineY = pad.top + cH;

    datasets.forEach(ds => {
        const pts = ds.data.map((v, i) => {
            const targetY = pad.top + cH - Math.min(v / maxVal, 1) * cH;
            const currentY = baselineY - (baselineY - targetY) * progress;
            return { x: pad.left + i * xStep, y: currentY };
        });

        // Bezier curve line
        ctx.beginPath();
        ctx.moveTo(pts[0].x, pts[0].y);
        for (let i = 0; i < pts.length - 1; i++) {
            const mx = (pts[i].x + pts[i+1].x) / 2;
            ctx.bezierCurveTo(mx, pts[i].y, mx, pts[i+1].y, pts[i+1].x, pts[i+1].y);
        }
        ctx.strokeStyle = ds.color;
        ctx.lineWidth = 2.5;
        ctx.lineJoin = 'round';
        ctx.stroke();

        // Dots (only reveal as progress increases)
        if (progress > 0.2) {
            const dotScale = Math.min((progress - 0.2) / 0.8, 1);
            pts.forEach(p => {
                ctx.beginPath();
                ctx.arc(p.x, p.y, 3.5 * dotScale, 0, Math.PI * 2);
                ctx.fillStyle = ds.color;
                ctx.fill();
                ctx.strokeStyle = '#FFFFFF';
                ctx.lineWidth = 2 * dotScale;
                ctx.stroke();
            });
        }
    });
}

// ==================================================
// 2. TIME-TO-HIRE TREND AREA CHART (ANIMATED)
// ==================================================
function renderTimeToHireTrendChart(progress = 1.0) {
    const canvas = document.getElementById('chart-timetohire-trend');
    const setup = setupCanvas(canvas, 240);
    if (!setup) return;

    const { ctx, width, height } = setup;
    const pad = { top: 32, right: 24, bottom: 36, left: 36 };
    const cW = width  - pad.left - pad.right;
    const cH = height - pad.top  - pad.bottom;

    ctx.clearRect(0, 0, width, height);

    const labels = ['Sep','Oct','Nov','Dec','Jan','Feb'];
    const data   = [32, 28, 25, 22, 20, 18];
    const maxVal = 40;
    const baselineY = pad.top + cH;

    // Y Grid & Labels
    ctx.font = '500 10.5px Inter, sans-serif';
    ctx.fillStyle = '#94A3B8';
    ctx.textAlign = 'right';
    ctx.textBaseline = 'middle';
    const ySteps = 4;
    for (let i = 0; i <= ySteps; i++) {
        const val = i * (maxVal / ySteps);
        const y   = pad.top + cH - (i / ySteps) * cH;
        ctx.fillText(val.toString(), pad.left - 6, y);
        ctx.strokeStyle = '#F1F5F9';
        ctx.lineWidth = 1;
        ctx.beginPath();
        ctx.moveTo(pad.left, y);
        ctx.lineTo(width - pad.right, y);
        ctx.stroke();
    }

    const xStep = cW / (labels.length - 1);
    const pts = data.map((v, i) => {
        const targetY = pad.top + cH - (v / maxVal) * cH;
        const currentY = baselineY - (baselineY - targetY) * progress;
        return { x: pad.left + i * xStep, y: currentY, val: v };
    });

    // X Axis Labels
    ctx.textAlign = 'center';
    ctx.textBaseline = 'alphabetic';
    labels.forEach((l, i) => ctx.fillText(l, pad.left + i * xStep, height - 8));

    // Gradient area fill
    const grad = ctx.createLinearGradient(0, pad.top, 0, pad.top + cH);
    grad.addColorStop(0, 'rgba(37,99,235,0.22)');
    grad.addColorStop(1, 'rgba(37,99,235,0.0)');

    ctx.beginPath();
    ctx.moveTo(pts[0].x, baselineY);
    ctx.lineTo(pts[0].x, pts[0].y);
    for (let i = 0; i < pts.length - 1; i++) {
        const mx = (pts[i].x + pts[i+1].x) / 2;
        ctx.bezierCurveTo(mx, pts[i].y, mx, pts[i+1].y, pts[i+1].x, pts[i+1].y);
    }
    ctx.lineTo(pts[pts.length-1].x, baselineY);
    ctx.closePath();
    ctx.fillStyle = grad;
    ctx.fill();

    // Main line
    ctx.beginPath();
    ctx.moveTo(pts[0].x, pts[0].y);
    for (let i = 0; i < pts.length - 1; i++) {
        const mx = (pts[i].x + pts[i+1].x) / 2;
        ctx.bezierCurveTo(mx, pts[i].y, mx, pts[i+1].y, pts[i+1].x, pts[i+1].y);
    }
    ctx.strokeStyle = '#2563EB';
    ctx.lineWidth = 3;
    ctx.lineJoin = 'round';
    ctx.stroke();

    // Value Labels and Dots
    if (progress > 0.4) {
        const alpha = Math.min((progress - 0.4) / 0.6, 1);
        ctx.save();
        ctx.globalAlpha = alpha;
        ctx.font = '700 11px Inter, sans-serif';
        ctx.textAlign = 'center';

        pts.forEach(p => {
            // Label
            ctx.fillStyle = '#1E293B';
            ctx.fillText(`${p.val}d`, p.x, p.y - 10);

            // Dot
            ctx.beginPath();
            ctx.arc(p.x, p.y, 4.5, 0, Math.PI * 2);
            ctx.fillStyle = '#2563EB';
            ctx.fill();
            ctx.strokeStyle = '#FFFFFF';
            ctx.lineWidth = 2;
            ctx.stroke();
        });
        ctx.restore();
    }
}

// ==================================================
// 3. SOURCE-WISE DONUT CHART (ANIMATED ARC SWEEP)
// ==================================================
function renderSourceDonutChart(progress = 1.0) {
    const canvas = document.getElementById('chart-source-donut');
    if (!canvas) return;

    const size = 140;
    const dpr = window.devicePixelRatio || 1;
    canvas.width  = size * dpr;
    canvas.height = size * dpr;
    canvas.style.width  = size + 'px';
    canvas.style.height = size + 'px';

    const ctx = canvas.getContext('2d');
    ctx.scale(dpr, dpr);
    ctx.clearRect(0, 0, size, size);

    const slices = [
        { pct: 42, color: '#2563EB' },
        { pct: 28, color: '#7C3AED' },
        { pct: 14, color: '#0284C7' },
        { pct:  8, color: '#EA580C' },
        { pct:  8, color: '#DB2777' }
    ];

    drawAnimatedDonut(ctx, size / 2, size / 2, 58, 38, slices, progress);
}

// ==================================================
// 4. EXPERIENCE LEVEL DONUT CHART (ANIMATED ARC SWEEP)
// ==================================================
function renderExpDonutChart(progress = 1.0) {
    const canvas = document.getElementById('chart-exp-donut');
    if (!canvas) return;

    const size = 140;
    const dpr = window.devicePixelRatio || 1;
    canvas.width  = size * dpr;
    canvas.height = size * dpr;
    canvas.style.width  = size + 'px';
    canvas.style.height = size + 'px';

    const ctx = canvas.getContext('2d');
    ctx.scale(dpr, dpr);
    ctx.clearRect(0, 0, size, size);

    const slices = [
        { pct: 28, color: '#2563EB' },
        { pct: 34, color: '#7C3AED' },
        { pct: 22, color: '#0284C7' },
        { pct: 10, color: '#EA580C' },
        { pct:  6, color: '#059669' }
    ];

    drawAnimatedDonut(ctx, size / 2, size / 2, 58, 38, slices, progress);
}

function drawAnimatedDonut(ctx, cx, cy, outerR, innerR, slices, progress) {
    const totalAngle = Math.PI * 2 * progress;
    let startAngle = -Math.PI / 2;

    slices.forEach(s => {
        const sliceAngle = (s.pct / 100) * Math.PI * 2;
        const actualSweep = Math.min(sliceAngle, Math.max(0, startAngle + sliceAngle - (-Math.PI / 2 + totalAngle)));

        const endAngle = startAngle + (sliceAngle * progress);

        ctx.beginPath();
        ctx.arc(cx, cy, outerR, startAngle, endAngle);
        ctx.arc(cx, cy, innerR, endAngle, startAngle, true);
        ctx.closePath();
        ctx.fillStyle = s.color;
        ctx.fill();
        ctx.strokeStyle = '#FFFFFF';
        ctx.lineWidth = 2;
        ctx.stroke();

        startAngle = endAngle;
    });
}

// ==================================================
// HTML PROGRESS BARS ANIMATION
// ==================================================
function animateHTMLBars() {
    const bars = document.querySelectorAll('.co-funnel-bar-fill, .co-role-item .bar-fill, .co-pass-row .fill');
    bars.forEach(bar => {
        const targetW = bar.style.width;
        if (targetW) {
            bar.setAttribute('data-target-width', targetW);
            bar.style.width = '0%';
            requestAnimationFrame(() => {
                setTimeout(() => {
                    bar.style.width = targetW;
                }, 50);
            });
        }
    });
}

// ==================================================
// INTERACTIVE CHART TOOLTIPS (HOVER EFFECT)
// ==================================================
function setupChartTooltips() {
    const trendCanvas = document.getElementById('chart-applications-trend');
    if (!trendCanvas) return;

    let tooltipEl = document.getElementById('co-chart-tooltip');
    if (!tooltipEl) {
        tooltipEl = document.createElement('div');
        tooltipEl.id = 'co-chart-tooltip';
        tooltipEl.className = 'co-chart-tooltip';
        document.body.appendChild(tooltipEl);
    }

    trendCanvas.addEventListener('mousemove', (e) => {
        const rect = trendCanvas.getBoundingClientRect();
        const mouseX = e.clientX - rect.left;
        const labels = ['Jan 13','Jan 17','Jan 21','Jan 25','Jan 29','Feb 02','Feb 06','Feb 10','Feb 12'];
        const padLeft = 44;
        const padRight = 24;
        const chartW = rect.width - padLeft - padRight;
        const xStep = chartW / (labels.length - 1);

        const index = Math.round((mouseX - padLeft) / xStep);
        if (index >= 0 && index < labels.length) {
            tooltipEl.style.display = 'block';
            tooltipEl.style.left = `${e.pageX + 12}px`;
            tooltipEl.style.top = `${e.pageY - 28}px`;
            tooltipEl.innerHTML = `<strong>${labels[index]}</strong><br>Applications: ${Math.round(98 * getPeriodMultiplier(activePeriod))}`;
        }
    });

    trendCanvas.addEventListener('mouseleave', () => {
        if (tooltipEl) tooltipEl.style.display = 'none';
    });
}

// ==================================================
// DATA FETCH & BINDING
// ==================================================
async function loadAnalytics(period = '30d') {
    try {
        const overview = await analyticsApi.getOverview();
        if (overview && overview.data) bindOverview(overview.data);
    } catch (e) {
        console.warn('Analytics using benchmark defaults for period:', period);
    }
}

function bindOverview(data) {
    const set = (id, val) => { const el = document.getElementById(id); if (el) el.textContent = val; };
    if (data.totalApplications !== undefined) set('stat-total-apps', data.totalApplications.toLocaleString());
    if (data.qualifiedCandidates !== undefined) set('stat-qualified', data.qualifiedCandidates.toLocaleString());
    if (data.avgTimeToHire !== undefined) set('stat-time-hire', `${data.avgTimeToHire} Days`);
    if (data.offerAcceptanceRate !== undefined) set('stat-acceptance', `${data.offerAcceptanceRate}%`);
}
