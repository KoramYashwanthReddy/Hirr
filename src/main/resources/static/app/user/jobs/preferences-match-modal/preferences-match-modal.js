/* ==========================================================================
   Preferences Match Modal JavaScript Controller
   ========================================================================== */

export function initPreferencesMatchModal() {
    window.openPreferencesMatchModal = function(salary, workplace, type) {
        if (salary && typeof salary === 'string' && document.getElementById('pm-salary-text')) {
            document.getElementById('pm-salary-text').textContent = salary;
        }
        if (workplace && typeof workplace === 'string' && document.getElementById('pm-workplace-text')) {
            document.getElementById('pm-workplace-text').textContent = workplace;
        }
        if (type && typeof type === 'string' && document.getElementById('pm-type-text')) {
            document.getElementById('pm-type-text').textContent = type;
        }

        const overlay = document.getElementById('pm-modal-overlay');
        if (overlay) {
            overlay.classList.add('active');
            document.body.style.overflow = 'hidden';
        }
    };

    window.closePreferencesMatchModal = function(event) {
        if (event) {
            event.preventDefault();
            event.stopPropagation();
        }

        const overlay = document.getElementById('pm-modal-overlay');
        if (overlay) {
            overlay.classList.remove('active');
            document.body.style.overflow = '';
        }
    };

    window.openEditPreferencesFromMatch = function() {
        window.closePreferencesMatchModal();
        if (typeof window.openOpenToWorkModal === 'function') {
            window.openOpenToWorkModal();
        }
    };
}
