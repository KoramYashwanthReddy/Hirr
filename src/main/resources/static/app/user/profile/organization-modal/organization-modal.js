import { confirmDiscard } from '../discard-modal/discard-modal.js';

let isModalLoaded = false;

export async function initOrganizationModal() {
    console.log('[Organization Modal] Initializing...');
    await ensureOrganizationHtmlLoaded();
    bindOrganizationEvents();
}

async function ensureOrganizationHtmlLoaded() {
    const container = document.getElementById('pf-organization-modal-container');
    if (!container) return;

    if (container.children.length > 0 && isModalLoaded) return;

    try {
        const response = await fetch('/app/user/profile/organization-modal/organization-modal.html');
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isModalLoaded = true;
            bindOrganizationEvents();
        }
    } catch (err) {
        console.error('[Organization Modal] Failed to load HTML:', err);
    }
}

export function openOrganizationModal() {
    ensureOrganizationHtmlLoaded().then(() => {
        const modal = document.getElementById('modal-organization');
        if (modal) modal.style.display = 'flex';
    });
}

export function closeOrganizationModal() {
    const modal = document.getElementById('modal-organization');
    if (modal) modal.style.display = 'none';
}

function bindOrganizationEvents() {
    const modal = document.getElementById('modal-organization');
    if (!modal) return;

    const closeBtn = document.getElementById('btn-close-organization');
    if (closeBtn && !closeBtn.dataset.bound) {
        closeBtn.dataset.bound = 'true';
        closeBtn.addEventListener('click', () => {
            closeOrganizationModal();
        });
    }

    modal.addEventListener('click', (e) => {
        if (e.target === modal) {
            confirmDiscard(closeOrganizationModal);
        }
    });

    const ongoingCheck = document.getElementById('org-ongoing-check');
    const endGroup = document.getElementById('org-end-group');
    if (ongoingCheck && endGroup && !ongoingCheck.dataset.bound) {
        ongoingCheck.dataset.bound = 'true';
        ongoingCheck.addEventListener('change', () => {
            endGroup.style.display = ongoingCheck.checked ? 'none' : 'flex';
        });
    }

    // Name Counter
    const nameInput = document.getElementById('org-name');
    const nameCounter = document.getElementById('org-name-counter');
    if (nameInput && nameCounter && !nameInput.dataset.bound) {
        nameInput.dataset.bound = 'true';
        nameInput.addEventListener('input', () => {
            nameCounter.textContent = `${nameInput.value.length}/255`;
        });
    }

    // Position Counter
    const posInput = document.getElementById('org-position');
    const posCounter = document.getElementById('org-position-counter');
    if (posInput && posCounter && !posInput.dataset.bound) {
        posInput.dataset.bound = 'true';
        posInput.addEventListener('input', () => {
            posCounter.textContent = `${posInput.value.length.toLocaleString()}/1,000`;
        });
    }

    // Description Counter
    const descTextarea = document.getElementById('org-desc');
    const descCounter = document.getElementById('org-desc-counter');
    if (descTextarea && descCounter && !descTextarea.dataset.bound) {
        descTextarea.dataset.bound = 'true';
        descTextarea.addEventListener('input', () => {
            descCounter.textContent = `${descTextarea.value.length.toLocaleString()}/2,000`;
        });
    }

    const form = document.getElementById('form-organization');
    if (form && !form.dataset.bound) {
        form.dataset.bound = 'true';
        form.addEventListener('submit', (e) => {
            e.preventDefault();
            const name = document.getElementById('org-name')?.value.trim();
            const pos = document.getElementById('org-position')?.value.trim();
            const assoc = document.getElementById('org-associated')?.value;
            const ongoing = document.getElementById('org-ongoing-check')?.checked;
            const desc = document.getElementById('org-desc')?.value.trim();

            console.log('[Organization Modal] Submitted:', { name, pos, assoc, ongoing, desc });
            closeOrganizationModal();
        });
    }
}
