import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { openTemplateViewModal } from '../template-view/template-view.js';

function startResumeBuilder() {
    try {
        initTopbar();
        initFooter();
    } catch (e) {
        console.warn('Topbar/Footer init warn:', e);
    }

    // Wire Filter Pills
    const filterPills = document.querySelectorAll('#rb-filter-pills-container .rb-filter-pill');
    const templateCards = document.querySelectorAll('#rb-templates-grid .rb-template-card');

    filterPills.forEach(pill => {
        pill.addEventListener('click', () => {
            filterPills.forEach(p => p.classList.remove('active'));
            pill.classList.add('active');

            const filter = pill.getAttribute('data-filter');
            templateCards.forEach(card => {
                const category = card.getAttribute('data-category') || '';
                if (filter === 'all' || category.includes(filter)) {
                    card.style.display = 'flex';
                } else {
                    card.style.display = 'none';
                }
            });
        });
    });

    // Wire Search Input
    const searchInput = document.getElementById('rb-search-input');
    if (searchInput) {
        searchInput.addEventListener('keyup', () => {
            const query = searchInput.value.toLowerCase();
            templateCards.forEach(card => {
                const text = card.textContent.toLowerCase();
                if (text.includes(query)) {
                    card.style.display = 'flex';
                } else {
                    card.style.display = 'none';
                }
            });
        });
    }

    // Wire View Buttons to open Template View Modal
    const viewButtons = document.querySelectorAll('.rb-btn-view');
    viewButtons.forEach((btn, index) => {
        btn.addEventListener('click', (e) => {
            e.preventDefault();
            e.stopPropagation();
            const keys = ['executive-modern', 'tech-minimalist', 'leadership-classic', 'compact-1page', 'silicon-valley-standard', 'director-clean'];
            const key = keys[index] || 'executive-modern';
            openTemplateViewModal(key);
        });
    });

    // Wire Edit Buttons to open Interactive Template Editor
    const editButtons = document.querySelectorAll('.rb-btn-edit');
    editButtons.forEach((btn, index) => {
        btn.addEventListener('click', (e) => {
            e.preventDefault();
            e.stopPropagation();
            const keys = ['executive-modern', 'tech-minimalist', 'leadership-classic', 'compact-1page', 'silicon-valley-standard', 'director-clean'];
            const key = keys[index] || 'executive-modern';
            window.location.href = `/app/user/template-edit/template-edit.html?template=${key}`;
        });
    });
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', startResumeBuilder);
} else {
    startResumeBuilder();
}
