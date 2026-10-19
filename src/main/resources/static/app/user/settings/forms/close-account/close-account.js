import { storage } from '/js/core/storage.js';
import { settingsApi } from '../../settings.api.js';

export function initCloseAccountForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-close-account');
    const continueBtn = document.getElementById('btn-continue-close-account');
    const cancelScheduledBtn = document.getElementById('btn-cancel-scheduled-deletion');
    const sorryTextEl = document.getElementById('close-account-sorry-text');

    const blockerBanner = document.getElementById('deletion-blocker-banner');
    const blockerMessage = document.getElementById('deletion-blocker-message');
    const scheduledBanner = document.getElementById('deletion-scheduled-banner');
    const scheduledMessage = document.getElementById('deletion-scheduled-message');
    const formContainer = document.getElementById('deletion-form-container');
    const feedbackAlert = document.getElementById('deletion-feedback-alert');

    const user = storage.getUser();
    if (sorryTextEl && user) {
        const firstName = (user.fullName || user.username || 'User').split(' ')[0];
        sorryTextEl.textContent = `${firstName}, we're sorry to see you go`;
    }

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (onBackCallback) onBackCallback();
        });
    }

    async function checkDeletionStatus() {
        try {
            const res = await settingsApi.getDeletionStatus();
            const statusData = res?.data || res;
            renderStatus(statusData);
        } catch (err) {
            console.warn('Failed to check deletion status:', err);
        }
    }

    function renderStatus(data) {
        if (!data) return;

        if (data.status === 'BLOCKED_DEPENDENCY') {
            blockerBanner.style.display = 'block';
            blockerMessage.textContent = data.blockerReason || 'Account deletion is blocked due to active ownership dependencies.';
            scheduledBanner.style.display = 'none';
            formContainer.style.display = 'none';
        } else if (data.status === 'SCHEDULED') {
            scheduledBanner.style.display = 'block';
            scheduledMessage.textContent = `Your account is scheduled for permanent closure on ${new Date(data.gracePeriodEndsAt).toLocaleDateString()}. Your data will be permanently wiped when the grace period expires.`;
            blockerBanner.style.display = 'none';
            formContainer.style.display = 'none';
        } else {
            blockerBanner.style.display = 'none';
            scheduledBanner.style.display = 'none';
            formContainer.style.display = 'block';
        }
    }

    if (continueBtn) {
        continueBtn.addEventListener('click', async () => {
            const reason = document.getElementById('close-account-reason')?.value;
            const password = document.getElementById('close-account-password')?.value;

            if (!confirm('Warning: Closing your account initiates deletion of your personal profile and job data. Are you sure you wish to proceed?')) {
                return;
            }

            continueBtn.disabled = true;
            continueBtn.textContent = 'Processing...';

            try {
                const res = await settingsApi.closeAccount(reason, password);
                const result = res?.data || res;

                if (result.blocked) {
                    renderStatus(result);
                    showFeedback('Account closure was blocked by active company ownership.', '#EF4444', '#FEF2F2');
                } else if (result.status === 'SCHEDULED') {
                    renderStatus(result);
                    showFeedback('Account deletion request scheduled. You have a 14-day grace period to cancel.', '#10B981', '#ECFDF5');
                }
            } catch (err) {
                console.error('Account deletion request error:', err);
                showFeedback(err?.message || 'Failed to submit deletion request', '#EF4444', '#FEF2F2');
            } finally {
                continueBtn.disabled = false;
                continueBtn.textContent = 'Schedule Account Deletion';
            }
        });
    }

    if (cancelScheduledBtn) {
        cancelScheduledBtn.addEventListener('click', async () => {
            cancelScheduledBtn.disabled = true;
            cancelScheduledBtn.textContent = 'Cancelling...';

            try {
                await settingsApi.cancelDeletionRequest();
                showFeedback('Account deletion request cancelled. Your account remains active.', '#10B981', '#ECFDF5');
                await checkDeletionStatus();
            } catch (err) {
                console.error('Failed to cancel deletion:', err);
                showFeedback(err?.message || 'Failed to cancel deletion request', '#EF4444', '#FEF2F2');
            } finally {
                cancelScheduledBtn.disabled = false;
                cancelScheduledBtn.textContent = 'Cancel Deletion Request';
            }
        });
    }

    function showFeedback(msg, textColor, bgColor) {
        if (!feedbackAlert) return;
        feedbackAlert.textContent = msg;
        feedbackAlert.style.color = textColor;
        feedbackAlert.style.backgroundColor = bgColor;
        feedbackAlert.style.display = 'block';
        setTimeout(() => {
            feedbackAlert.style.display = 'none';
        }, 5000);
    }

    checkDeletionStatus();
}
