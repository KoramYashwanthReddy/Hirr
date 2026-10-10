/* ==========================================================================
   Preferences Modal Controller JS
   ========================================================================== */

export function initPreferencesModal() {
    window.openPreferencesModal = function (e) {
        if (e) e.stopPropagation();
        const overlay = document.getElementById('pref-modal-overlay');
        if (overlay) {
            overlay.classList.add('active');
            document.body.style.overflow = 'hidden';
        }
    };

    window.closePreferencesModal = function (e) {
        if (e) e.stopPropagation();
        const overlay = document.getElementById('pref-modal-overlay');
        if (overlay) {
            overlay.classList.remove('active');
            document.body.style.overflow = '';
        }
    };
}
