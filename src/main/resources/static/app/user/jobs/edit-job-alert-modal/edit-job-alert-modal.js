import { jobsApi } from '../jobs.api.js';

export function initEditJobAlertModal() {
    let currentAlertId = null;

    window.openEditJobAlertModal = function(id, title, location, frequency = 'daily', notifType = 'email_and_notification') {
        currentAlertId = id;

        // Close Job Alerts Modal first if open
        const jaOverlay = document.getElementById('ja-modal-overlay');
        if (jaOverlay) {
            jaOverlay.classList.remove('active');
        }

        const titleEl = document.getElementById('eja-target-title');
        const locationEl = document.getElementById('eja-target-location');

        if (titleEl && title) titleEl.textContent = title;
        if (locationEl && location) locationEl.textContent = location;

        // Set radio selections for frequency & notification type
        const freqRadio = document.querySelector(`input[name="eja_frequency"][value="${frequency}"]`);
        if (freqRadio) freqRadio.checked = true;

        const notifRadio = document.querySelector(`input[name="eja_notification"][value="${notifType}"]`);
        if (notifRadio) notifRadio.checked = true;

        const overlay = document.getElementById('eja-modal-overlay');
        if (overlay) {
            overlay.classList.add('active');
            document.body.style.overflow = 'hidden';
        }
    };

    window.closeEditJobAlertModal = function(event) {
        if (event) {
            event.preventDefault();
            event.stopPropagation();
        }

        const overlay = document.getElementById('eja-modal-overlay');
        if (overlay) {
            overlay.classList.remove('active');
            document.body.style.overflow = '';
        }
    };

    window.backToJobAlertsModal = function() {
        window.closeEditJobAlertModal();
        window.openJobAlertsModal();
    };

    window.saveJobAlertChanges = async function() {
        const title = document.getElementById('eja-target-title')?.textContent || 'Job Alert';
        const location = document.getElementById('eja-target-location')?.textContent || 'Remote';
        const frequency = document.querySelector('input[name="eja_frequency"]:checked')?.value || 'daily';
        const notificationType = document.querySelector('input[name="eja_notification"]:checked')?.value || 'email_and_notification';

        if (currentAlertId) {
            try {
                await jobsApi.updateJobAlert(currentAlertId, {
                    title: title,
                    location: location,
                    frequency: frequency,
                    notificationType: notificationType
                });
            } catch (err) {
                console.error('[EditJobAlert] Error updating job alert:', err);
            }
        }

        window.closeEditJobAlertModal();
        window.openJobAlertsModal();
    };

    window.deleteCurrentJobAlert = async function() {
        if (confirm('Are you sure you want to delete this job alert?')) {
            if (currentAlertId) {
                try {
                    await jobsApi.deleteJobAlert(currentAlertId);
                } catch (err) {
                    console.error('[EditJobAlert] Error deleting job alert:', err);
                }
            }

            window.closeEditJobAlertModal();
            window.openJobAlertsModal();
        }
    };
}
