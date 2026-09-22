import { initNavbar } from './components/navbar.js';
import { initAuthModal } from './components/modal.js';
import { initMobileMenu } from './components/mobile-menu.js';
import { initReveal } from './components/reveal.js';
import { initFaq } from './components/faq.js';

document.addEventListener('DOMContentLoaded', () => {
    document.body.classList.add('js-loaded');
    try { initNavbar(); } catch(e){}
    try { initAuthModal(); } catch(e){}
    try { initMobileMenu(); } catch(e){}
    try { initReveal(); } catch(e){}
    try { initFaq(); } catch(e){}
});
