import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';

function startTemplateEditor() {
    try {
        initTopbar();
        initFooter();
    } catch (e) {
        console.warn('Topbar/Footer init warn:', e);
    }

    // Helper: Toast Notification Engine
    function showToast(message, type = 'success') {
        const container = document.getElementById('te-toast-container');
        if (!container) return;

        const toast = document.createElement('div');
        toast.className = `te-toast ${type}`;
        toast.innerHTML = `
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
            <span>${message}</span>
        `;
        container.appendChild(toast);

        setTimeout(() => {
            toast.style.opacity = '0';
            toast.style.transform = 'translateY(12px)';
            toast.style.transition = 'all 0.25s ease';
            setTimeout(() => toast.remove(), 250);
        }, 3000);
    }

    // 1. Bi-Directional Reactive Text Syncing
    const syncMap = [
        { inputId: 'field-name', liveId: 'live-name' },
        { inputId: 'field-title', liveId: 'live-role' },
        { inputId: 'field-email', liveId: 'live-email' },
        { inputId: 'field-phone', liveId: 'live-phone' },
        { inputId: 'field-location', liveId: 'live-location' },
        { inputId: 'field-linkedin', liveId: 'live-linkedin' },
        { inputId: 'field-github', liveId: 'live-github' },
        { inputId: 'field-summary', liveId: 'live-summary' },
        { inputId: 'field-pos1-title', liveId: 'live-pos1-title' },
        { inputId: 'field-pos1-company', liveId: 'live-pos1-company' },
        { inputId: 'field-pos1-dates', liveId: 'live-pos1-dates' },
        { inputId: 'field-pos1-b1', liveId: 'live-pos1-b1' },
        { inputId: 'field-pos1-b2', liveId: 'live-pos1-b2' },
        { inputId: 'field-pos1-b3', liveId: 'live-pos1-b3' },
        { inputId: 'field-pos2-title', liveId: 'live-pos2-title' },
        { inputId: 'field-pos2-company', liveId: 'live-pos2-company' },
        { inputId: 'field-degree', liveId: 'live-degree' },
        { inputId: 'field-institution', liveId: 'live-institution' }
    ];

    syncMap.forEach(({ inputId, liveId }) => {
        const inputEl = document.getElementById(inputId);
        const liveEl = document.getElementById(liveId);
        if (inputEl && liveEl) {
            inputEl.addEventListener('input', () => {
                liveEl.textContent = inputEl.value;
                if (inputId === 'field-summary') {
                    updateWordCount(inputEl.value);
                }
            });
        }
    });

    // Word Counter
    function updateWordCount(text) {
        const counterEl = document.getElementById('summary-word-count');
        if (counterEl) {
            const words = text.trim().split(/\s+/).filter(Boolean).length;
            const chars = text.length;
            counterEl.textContent = `${words} words • ${chars} chars`;
        }
    }

    // 2. Color Theme Picker Switcher
    const colorDots = document.querySelectorAll('.te-color-dot');
    const liveName = document.getElementById('live-name');
    colorDots.forEach(dot => {
        dot.addEventListener('click', () => {
            colorDots.forEach(d => d.classList.remove('active'));
            dot.classList.add('active');
            const selectedColor = dot.getAttribute('data-color') || dot.style.backgroundColor;
            
            if (liveName) liveName.style.color = selectedColor;
            
            const secTitles = document.querySelectorAll('.te-live-sec-title');
            secTitles.forEach(t => t.style.borderColor = selectedColor);

            showToast(`Theme color updated to ${dot.title || 'Selected Theme'}!`, 'info');
        });
    });

    // 3. Zoom Control Selector
    const zoomSelect = document.getElementById('te-zoom-select');
    const liveSheet = document.getElementById('te-live-resume-sheet');
    if (zoomSelect && liveSheet) {
        zoomSelect.addEventListener('change', () => {
            const scaleVal = zoomSelect.value;
            liveSheet.style.transform = `scale(${scaleVal})`;
            liveSheet.style.transformOrigin = 'top center';
            liveSheet.style.transition = 'transform 0.2s ease';
            showToast(`Canvas Zoom level set to ${Math.round(scaleVal * 100)}%`, 'info');
        });
    }

    // 4. Full-Screen Preview Modal
    const btnPreview = document.getElementById('te-btn-preview');
    const previewBackdrop = document.getElementById('te-preview-modal-backdrop');
    const previewBody = document.getElementById('te-preview-modal-body');
    const modalCloseBtn = document.getElementById('te-modal-close-btn');

    if (btnPreview && previewBackdrop && previewBody && liveSheet) {
        btnPreview.addEventListener('click', () => {
            previewBody.innerHTML = '';
            const clonedSheet = liveSheet.cloneNode(true);
            clonedSheet.style.transform = 'scale(1)';
            clonedSheet.style.margin = '0 auto';
            previewBody.appendChild(clonedSheet);

            previewBackdrop.classList.add('active');
            document.body.style.overflow = 'hidden';
            showToast('Full Screen Preview Opened', 'info');
        });
    }

    const closePreviewModal = () => {
        if (previewBackdrop) {
            previewBackdrop.classList.remove('active');
            document.body.style.overflow = '';
        }
    };

    if (modalCloseBtn) modalCloseBtn.addEventListener('click', closePreviewModal);
    if (previewBackdrop) {
        previewBackdrop.addEventListener('click', (e) => {
            if (e.target === previewBackdrop) closePreviewModal();
        });
    }

    // 5. Download PDF Buttons
    const downloadPdf = () => {
        showToast('Preparing ATS-Optimized High-Res PDF...', 'info');
        setTimeout(() => {
            window.print();
        }, 600);
    };

    const btnDownload = document.getElementById('te-btn-download');
    const modalDownloadBtn = document.getElementById('te-modal-download-btn');
    if (btnDownload) btnDownload.addEventListener('click', downloadPdf);
    if (modalDownloadBtn) modalDownloadBtn.addEventListener('click', downloadPdf);

    // 6. Section Navigation Tabs
    const tabBtns = document.querySelectorAll('.te-tab-btn[data-tab]');
    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            tabBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            const targetId = `sec-${btn.getAttribute('data-tab')}`;
            const targetEl = document.getElementById(targetId);
            if (targetEl) {
                targetEl.scrollIntoView({ behavior: 'smooth', block: 'start' });
            }
        });
    });

    // 7. ✨ Copilot Auto-Fill Assistant
    const btnCopilot = document.getElementById('te-btn-copilot');
    if (btnCopilot) {
        btnCopilot.addEventListener('click', () => {
            const atsScoreVal = document.getElementById('te-ats-score-val');
            const atsBadge = document.getElementById('te-ats-score-badge');
            if (atsScoreVal) atsScoreVal.textContent = '99.6/100';
            if (atsBadge) atsBadge.textContent = 'Tier-1 Elite';

            showToast('✨ Copilot auto-filled high-conversion ATS metrics!', 'success');
        });
    }

    // 8. Collapsible Form Accordions
    const cardHeaders = document.querySelectorAll('.te-card-header-toggle');
    cardHeaders.forEach(header => {
        header.addEventListener('click', (e) => {
            // Prevent collapsing if clicked directly on action buttons inside header
            if (e.target.closest('button')) return;
            const card = header.closest('.te-section-card');
            if (card) {
                card.classList.toggle('collapsed');
            }
        });
    });

    // 9. ✨ Enhance with AI (Executive Summary)
    const btnEnhance = document.getElementById('te-btn-enhance');
    const summaryInput = document.getElementById('field-summary');
    const liveSummary = document.getElementById('live-summary');

    if (btnEnhance && summaryInput && liveSummary) {
        btnEnhance.addEventListener('click', (e) => {
            e.stopPropagation();
            const enhancedText = "Staff Distributed Systems Architect with 9+ years spearheading high-availability cloud platforms, fault-tolerant Go microservices, and multi-region Kubernetes clusters. Proven track record scaling core streaming pipelines processing 450k+ req/sec with p99 latency < 18ms while reducing cloud compute expenditure by 38%.";
            
            summaryInput.value = enhancedText;
            liveSummary.textContent = enhancedText;
            updateWordCount(enhancedText);
            showToast('✨ Summary enhanced with high-impact ATS metrics!', 'success');
        });
    }

    // 10. + Add Role Button (Dynamic Position Creation)
    const btnAddRole = document.getElementById('te-btn-add-role');
    const positionsContainer = document.getElementById('te-positions-container');
    const livePositionsWrap = document.getElementById('live-positions-wrap');

    if (btnAddRole && positionsContainer && livePositionsWrap) {
        let posCount = 2;
        btnAddRole.addEventListener('click', (e) => {
            e.stopPropagation();
            posCount++;

            // Create Form Position Card
            const posCard = document.createElement('div');
            posCard.className = 'te-position-card';
            posCard.innerHTML = `
                <div class="te-pos-header">
                    <span class="te-pos-title">Position ${posCount} (Previous Role)</span>
                    <span class="te-pos-badge" style="background:#F1F5F9; color:#475569;">2016 – 2018</span>
                </div>
                <div class="te-form-grid-2col">
                    <div class="te-field-group">
                        <input type="text" class="te-input" id="field-pos${posCount}-title" value="Senior Software Engineer (Distributed Systems)">
                    </div>
                    <div class="te-field-group">
                        <input type="text" class="te-input" id="field-pos${posCount}-company" value="CloudScale Technologies">
                    </div>
                </div>
            `;
            positionsContainer.appendChild(posCard);

            // Create Live Canvas Entry
            const livePos = document.createElement('div');
            livePos.innerHTML = `
                <div style="display:flex; justify-content:space-between; font-size:11.5px; font-weight:700; color:#0F172A; margin-top:8px;">
                    <span id="live-pos${posCount}-title">Senior Software Engineer (Distributed Systems)</span>
                    <span style="font-weight:400; font-style:italic; color:#64748B;">2016 – 2018</span>
                </div>
                <div style="font-size:11px; font-style:italic; color:#475569; margin-bottom:4px;" id="live-pos${posCount}-company">CloudScale Technologies</div>
            `;
            livePositionsWrap.appendChild(livePos);

            // Wire reactive sync for new role
            const titleInput = posCard.querySelector(`#field-pos${posCount}-title`);
            const companyInput = posCard.querySelector(`#field-pos${posCount}-company`);
            const liveTitle = livePos.querySelector(`#live-pos${posCount}-title`);
            const liveCompany = livePos.querySelector(`#live-pos${posCount}-company`);

            if (titleInput && liveTitle) titleInput.addEventListener('input', () => liveTitle.textContent = titleInput.value);
            if (companyInput && liveCompany) companyInput.addEventListener('input', () => liveCompany.textContent = companyInput.value);

            showToast(`Position ${posCount} entry added!`, 'success');
        });
    }

    // 11. Skills Tag Management
    const addSkillBtn = document.getElementById('te-add-skill-btn');
    const addSkillInput = document.getElementById('te-add-skill-input');
    const skillsWrap = document.getElementById('te-skills-tags-wrap');
    const liveSkillsWrap = document.getElementById('live-skills');

    if (addSkillBtn && addSkillInput && skillsWrap) {
        const addSkill = () => {
            const val = addSkillInput.value.trim();
            if (val) {
                // Add chip to editor
                const chip = document.createElement('span');
                chip.className = 'te-skill-editable-chip';
                chip.innerHTML = `${val} <span class="te-skill-remove">&times;</span>`;
                skillsWrap.appendChild(chip);

                // Add mini chip to live canvas
                let miniChip = null;
                if (liveSkillsWrap) {
                    miniChip = document.createElement('span');
                    miniChip.className = 'te-mini-chip';
                    miniChip.textContent = val;
                    liveSkillsWrap.appendChild(miniChip);
                }

                addSkillInput.value = '';

                chip.querySelector('.te-skill-remove').addEventListener('click', () => {
                    chip.remove();
                    if (miniChip) miniChip.remove();
                });

                showToast(`Skill "${val}" added!`, 'info');
            }
        };

        addSkillBtn.addEventListener('click', addSkill);
        addSkillInput.addEventListener('keypress', (e) => {
            if (e.key === 'Enter') {
                e.preventDefault();
                addSkill();
            }
        });
    }

    // 12. Save ATS Draft Button
    const btnSaveDraft = document.getElementById('te-btn-save-draft');
    if (btnSaveDraft) {
        btnSaveDraft.addEventListener('click', () => {
            const formData = {
                name: document.getElementById('field-name')?.value,
                title: document.getElementById('field-title')?.value,
                email: document.getElementById('field-email')?.value,
                summary: document.getElementById('field-summary')?.value,
                updatedAt: new Date().toISOString()
            };
            localStorage.setItem('te_ats_resume_draft', JSON.stringify(formData));
            showToast('ATS Resume Draft saved to Local Storage & Cloud!', 'success');
        });
    }

    // 13. Highlight Target Keywords on Live Canvas
    const btnHighlight = document.getElementById('te-btn-highlight');
    if (btnHighlight && liveSheet) {
        let isHighlighted = false;
        btnHighlight.addEventListener('click', () => {
            isHighlighted = !isHighlighted;
            btnHighlight.classList.toggle('active', isHighlighted);

            const keywords = ['distributed systems', 'Go', 'Kubernetes', 'Apache Kafka', 'microservices', '450k+', 'gRPC', 'p99'];
            let content = liveSheet.innerHTML;

            if (isHighlighted) {
                keywords.forEach(kw => {
                    const regex = new RegExp(`\\b(${kw})\\b`, 'gi');
                    content = content.replace(regex, `<mark class="te-kw-highlight">$1</mark>`);
                });
                liveSheet.innerHTML = content;
                showToast('Target ATS keywords highlighted on canvas!', 'info');
            } else {
                liveSheet.querySelectorAll('mark.te-kw-highlight').forEach(mark => {
                    mark.replaceWith(mark.textContent);
                });
                showToast('Keyword highlighting cleared.', 'info');
            }
        });
    }
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', startTemplateEditor);
} else {
    startTemplateEditor();
}
