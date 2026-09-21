import { initNavbar } from '../components/navbar.js';
import { initMobileMenu } from '../components/mobile-menu.js';
import { initAuthModal } from '../components/modal.js';

export function initOrganizationPage() {
    initNavbar();
    initMobileMenu();
    initAuthModal();

    // Smooth scrolling for page anchors
    document.querySelectorAll('a[href^="#"]').forEach(anchor => {
        anchor.addEventListener('click', function (e) {
            const targetId = this.getAttribute('href');
            if (targetId && targetId !== '#') {
                const targetElement = document.querySelector(targetId);
                if (targetElement) {
                    e.preventDefault();
                    targetElement.scrollIntoView({ behavior: 'smooth' });
                }
            }
        });
    });
}

document.addEventListener('DOMContentLoaded', () => {
    initOrganizationPage();
});
