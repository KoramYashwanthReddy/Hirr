/**
 * Recommendation Modal Controller (2-Step Flow)
 * File: src/main/resources/static/app/user/profile/recommendation-modal/recommendation-modal.js
 */

import { confirmDiscard } from '../discard-modal/discard-modal.js';

let isModalLoaded = false;

export async function initRecommendationModal() {
    console.log('[Recommendation Modal] Initializing...');
    await ensureRecommendationHtmlLoaded();
    bindRecommendationEvents();
}

async function ensureRecommendationHtmlLoaded() {
    const container = document.getElementById('pf-recommendation-modal-container');
    if (!container) return;

    if (container.children.length > 0 && isModalLoaded) return;

    try {
        const response = await fetch('/app/user/profile/recommendation-modal/recommendation-modal.html');
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isModalLoaded = true;
            bindRecommendationEvents();
        }
    } catch (err) {
        console.error('[Recommendation Modal] Failed to load HTML:', err);
    }
}

export function openRecommendationModal() {
    ensureRecommendationHtmlLoaded().then(() => {
        const modal = document.getElementById('modal-recommendation');
        if (modal) {
            showStep(1);
            modal.style.display = 'flex';
        }
    });
}

export function closeRecommendationModal() {
    const modal = document.getElementById('modal-recommendation');
    if (modal) modal.style.display = 'none';
}

function showStep(stepNum) {
    const step1 = document.getElementById('rec-step-1');
    const step2 = document.getElementById('rec-step-2');
    const title = document.getElementById('rec-modal-title');

    if (stepNum === 1) {
        if (step1) step1.style.display = 'block';
        if (step2) step2.style.display = 'none';
        if (title) title.textContent = 'Ask for a recommendation';
    } else if (stepNum === 2) {
        if (step1) step1.style.display = 'none';
        if (step2) step2.style.display = 'block';
        const targetName = document.getElementById('rec-search-input')?.value.trim() || 'ADHARSH KUMAR';
        if (title) title.textContent = `Ask ${targetName} to recommend you`;
    }
}

function bindRecommendationEvents() {
    const modal = document.getElementById('modal-recommendation');
    if (!modal) return;

    const closeBtn = document.getElementById('btn-close-recommendation');
    if (closeBtn && !closeBtn.dataset.bound) {
        closeBtn.dataset.bound = 'true';
        closeBtn.addEventListener('click', () => {
            closeRecommendationModal();
        });
    }

    modal.addEventListener('click', (e) => {
        if (e.target === modal) {
            confirmDiscard(closeRecommendationModal);
        }
    });

    const btnContinue = document.getElementById('btn-rec-step1-continue');
    if (btnContinue && !btnContinue.dataset.bound) {
        btnContinue.dataset.bound = 'true';
        btnContinue.addEventListener('click', () => {
            const searchVal = document.getElementById('rec-search-input')?.value.trim();
            if (!searchVal) return;
            showStep(2);
        });
    }

    const btnBack = document.getElementById('btn-rec-step2-back');
    if (btnBack && !btnBack.dataset.bound) {
        btnBack.dataset.bound = 'true';
        btnBack.addEventListener('click', () => {
            showStep(1);
        });
    }

    const btnSend = document.getElementById('btn-rec-step2-send');
    if (btnSend && !btnSend.dataset.bound) {
        btnSend.dataset.bound = 'true';
        btnSend.addEventListener('click', () => {
            const relationship = document.getElementById('rec-relationship')?.value;
            const message = document.getElementById('rec-message')?.value;
            console.log('[Recommendation Modal] Recommendation sent:', { relationship, message });
            closeRecommendationModal();
        });
    }
}
