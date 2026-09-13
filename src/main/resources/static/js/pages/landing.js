import { initNavbar } from '../components/navbar.js';
import { initMobileMenu } from '../components/mobile-menu.js';
import { initFaq } from '../components/faq.js';
import { initAuthModal } from '../components/modal.js';
import { initReveal } from '../components/reveal.js';

export function initLandingPage() {
    initNavbar();
    initMobileMenu();
    initFaq();
    initAuthModal();
    initReveal();

    const dismissBtn = document.querySelector('.announcement-dismiss');
    const announcementBar = document.querySelector('.announcement-bar');
    if (dismissBtn && announcementBar) {
        if (localStorage.getItem('hyrr_announcement_dismissed') === 'true') {
            announcementBar.style.display = 'none';
        }
        dismissBtn.addEventListener('click', () => {
            announcementBar.style.display = 'none';
            localStorage.setItem('hyrr_announcement_dismissed', 'true');
        });
    }
}