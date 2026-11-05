/**
 * Upgrade FAQ Accordion Component
 * Subfolder: frontend/app/user/upgrade/faq/faq.js
 */

export function initFaq() {
    const accordion = document.getElementById('upg-faq-accordion');
    if (!accordion) return;

    // Attach single delegated click handler to the accordion container
    accordion.addEventListener('click', (e) => {
        const btn = e.target.closest('.upg-faq-question');
        if (!btn) return;

        e.preventDefault();
        e.stopPropagation();

        const item = btn.closest('.upg-faq-item');
        if (!item) return;

        const isCurrentlyActive = item.classList.contains('active');

        // Close all accordion items for clean single-expansion
        const allItems = accordion.querySelectorAll('.upg-faq-item');
        allItems.forEach((el) => {
            el.classList.remove('active');
            const qBtn = el.querySelector('.upg-faq-question');
            if (qBtn) {
                qBtn.setAttribute('aria-expanded', 'false');
            }
        });

        // Toggle selected item
        if (!isCurrentlyActive) {
            item.classList.add('active');
            btn.setAttribute('aria-expanded', 'true');
        }
    });

    // Keyboard navigation (Enter / Space)
    accordion.addEventListener('keydown', (e) => {
        if (e.key === 'Enter' || e.key === ' ') {
            const btn = e.target.closest('.upg-faq-question');
            if (btn) {
                e.preventDefault();
                btn.click();
            }
        }
    });
}

