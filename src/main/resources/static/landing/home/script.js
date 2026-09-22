import { landingApi } from './api.js';
import { initNavbar } from '/js/components/navbar.js';
import { initAuthModal } from '/js/components/modal.js';
import { initMobileMenu } from '/js/components/mobile-menu.js';
import { initReveal } from '/js/components/reveal.js';
import { initFaq } from '/js/components/faq.js';

document.addEventListener('DOMContentLoaded', () => {
    document.body.classList.add('js-loaded');
    try { initNavbar(); } catch (e) { }
    try { initAuthModal(); } catch (e) { }
    try { initMobileMenu(); } catch (e) { }
    try { initReveal(); } catch (e) { }
    try { initFaq(); } catch (e) { }

    const dismissBtn = document.querySelector('.announcement-dismiss');
    const bar = document.querySelector('.announcement-bar');
    if (dismissBtn && bar) {
        dismissBtn.addEventListener('click', () => {
            bar.style.display = 'none';
        });
    }

    document.querySelectorAll('a[href^="#"]').forEach(anchor => {
        anchor.addEventListener('click', function (e) {
            const targetId = this.getAttribute('href');
            if (targetId && targetId !== '#') {
                const targetEl = document.querySelector(targetId);
                if (targetEl) {
                    e.preventDefault();
                    targetEl.scrollIntoView({ behavior: 'smooth' });
                }
            }
        });
    });
});
