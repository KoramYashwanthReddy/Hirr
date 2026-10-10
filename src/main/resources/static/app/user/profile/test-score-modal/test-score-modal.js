import { confirmDiscard } from '../discard-modal/discard-modal.js';

let isModalLoaded = false;

export async function initTestScoreModal() {
    console.log('[Test Score Modal] Initializing...');
    await ensureTestScoreHtmlLoaded();
    bindTestScoreEvents();
}

async function ensureTestScoreHtmlLoaded() {
    const container = document.getElementById('pf-test-score-modal-container');
    if (!container) return;

    if (container.children.length > 0 && isModalLoaded) return;

    try {
        const response = await fetch('/app/user/profile/test-score-modal/test-score-modal.html');
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isModalLoaded = true;
            bindTestScoreEvents();
        }
    } catch (err) {
        console.error('[Test Score Modal] Failed to load HTML:', err);
    }
}

export function openTestScoreModal() {
    ensureTestScoreHtmlLoaded().then(() => {
        const modal = document.getElementById('modal-test-score');
        if (modal) modal.style.display = 'flex';
    });
}

export function closeTestScoreModal() {
    const modal = document.getElementById('modal-test-score');
    if (modal) modal.style.display = 'none';
}

function bindTestScoreEvents() {
    const modal = document.getElementById('modal-test-score');
    if (!modal) return;

    const closeBtn = document.getElementById('btn-close-test-score');
    if (closeBtn && !closeBtn.dataset.bound) {
        closeBtn.dataset.bound = 'true';
        closeBtn.addEventListener('click', () => {
            closeTestScoreModal();
        });
    }

    modal.addEventListener('click', (e) => {
        if (e.target === modal) {
            confirmDiscard(closeTestScoreModal);
        }
    });

    // Title Counter
    const titleInput = document.getElementById('ts-title');
    const titleCounter = document.getElementById('ts-title-counter');
    if (titleInput && titleCounter && !titleInput.dataset.bound) {
        titleInput.dataset.bound = 'true';
        titleInput.addEventListener('input', () => {
            titleCounter.textContent = `${titleInput.value.length}/255`;
        });
    }

    // Score Counter
    const scoreInput = document.getElementById('ts-score');
    const scoreCounter = document.getElementById('ts-score-counter');
    if (scoreInput && scoreCounter && !scoreInput.dataset.bound) {
        scoreInput.dataset.bound = 'true';
        scoreInput.addEventListener('input', () => {
            scoreCounter.textContent = `${scoreInput.value.length}/20`;
        });
    }

    // Description Counter
    const descTextarea = document.getElementById('ts-desc');
    const descCounter = document.getElementById('ts-desc-counter');
    if (descTextarea && descCounter && !descTextarea.dataset.bound) {
        descTextarea.dataset.bound = 'true';
        descTextarea.addEventListener('input', () => {
            descCounter.textContent = `${descTextarea.value.length.toLocaleString()}/2,000`;
        });
    }

    const form = document.getElementById('form-test-score');
    if (form && !form.dataset.bound) {
        form.dataset.bound = 'true';
        form.addEventListener('submit', (e) => {
            e.preventDefault();
            const title = document.getElementById('ts-title')?.value.trim();
            const assoc = document.getElementById('ts-associated')?.value;
            const score = document.getElementById('ts-score')?.value.trim();
            const month = document.getElementById('ts-month')?.value;
            const year = document.getElementById('ts-year')?.value;
            const desc = document.getElementById('ts-desc')?.value.trim();

            console.log('[Test Score Modal] Submitted:', { title, assoc, score, month, year, desc });
            closeTestScoreModal();
        });
    }
}
