export function initActiveSessionsForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-active-sessions');
    const endAllBtn = document.getElementById('btn-end-all-sessions');
    const endBtns = document.querySelectorAll('.st-link-end-session');

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (onBackCallback) onBackCallback();
        });
    }

    if (endAllBtn) {
        endAllBtn.addEventListener('click', () => {
            if (confirm('Are you sure you want to end all other active sessions?')) {
                const sessionCards = document.querySelectorAll('.st-session-card');
                sessionCards.forEach(card => card.remove());
                alert('🔒 All other active sessions have been terminated.');
            }
        });
    }

    endBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            const card = btn.closest('.st-session-card');
            if (card) {
                card.remove();
                alert('✓ Session ended successfully.');
            }
        });
    });
}
