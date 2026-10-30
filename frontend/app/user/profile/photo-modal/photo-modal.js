/**
 * Profile Photo Modal Component Logic
 */
import { openEditPhotoModal } from '../edit-photo-modal/edit-photo-modal.js';

export function syncAvatarToModalPreview() {
    const avatarEl = document.getElementById('pf-avatar');
    const avatarModalPreview = document.getElementById('pf-avatar-modal-preview');
    if (!avatarEl || !avatarModalPreview) return;

    const bg = avatarEl.style.background;
    const transform = avatarEl.style.transform;
    const filter = avatarEl.style.filter;

    if (bg && bg.includes('url')) {
        avatarModalPreview.style.background = bg;
        avatarModalPreview.style.transform = transform || 'none';
        avatarModalPreview.style.filter = filter || 'none';
        avatarModalPreview.innerHTML = '';
    } else {
        avatarModalPreview.style.background = '#2D3748';
        avatarModalPreview.style.transform = 'none';
        avatarModalPreview.style.filter = 'none';
        avatarModalPreview.innerHTML = `
            <svg width="140" height="140" viewBox="0 0 24 24" fill="#64748B" style="opacity: 0.85;">
                <path d="M12 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm0 2c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z"/>
            </svg>
        `;
    }
}

export function initProfilePhotoModal() {
    // 1. Visibility toggle button
    const visBtn = document.getElementById('btn-photo-visibility');
    const visTxt = document.getElementById('txt-photo-visibility');
    const visLevels = ['Anyone', 'Connections only', 'Your network'];
    let currentVisIdx = 0;

    visBtn?.addEventListener('click', (e) => {
        e.stopPropagation();
        currentVisIdx = (currentVisIdx + 1) % visLevels.length;
        if (visTxt) visTxt.textContent = visLevels[currentVisIdx];
    });

    // 2. Edit button triggers edit-photo-modal
    document.getElementById('btn-avatar-action-edit')?.addEventListener('click', (e) => {
        e.stopPropagation();
        e.preventDefault();
        if (window.closeModal) {
            window.closeModal('modal-profile-photo');
        } else {
            document.getElementById('modal-profile-photo')?.classList.remove('active');
        }
        openEditPhotoModal('avatar');
    });

    // 3. Update photo button triggers hidden file input
    document.getElementById('btn-avatar-action-add')?.addEventListener('click', (e) => {
        e.stopPropagation();
        e.preventDefault();
        const avatarFileInput = document.getElementById('input-avatar-file');
        if (avatarFileInput) avatarFileInput.click();
    });

    // 4. Frames button
    document.getElementById('btn-avatar-action-frames')?.addEventListener('click', (e) => {
        e.stopPropagation();
        e.preventDefault();
        const avatarEl = document.getElementById('pf-avatar');
        if (avatarEl) {
            const hasFrame = avatarEl.classList.toggle('open-to-work-ring');
            alert(hasFrame ? '🎉 #OPENTOWORK Green Frame Badge applied to profile photo!' : 'Removed photo frame.');
        }
    });

    // 5. Delete photo button
    document.getElementById('btn-avatar-action-delete')?.addEventListener('click', (e) => {
        e.stopPropagation();
        e.preventDefault();
        if (confirm('Are you sure you want to delete your profile photo?')) {
            const avatarEl = document.getElementById('pf-avatar');
            const avatarModalPreview = document.getElementById('pf-avatar-modal-preview');
            const nameEl = document.getElementById('pf-name');
            const candidateName = nameEl ? nameEl.textContent.trim() : '';
            const initials = candidateName ? candidateName.split(/\s+/).map(p => p[0]).join('').substring(0, 2).toUpperCase() : '--';

            if (avatarEl) {
                avatarEl.style.background = '#1E293B';
                avatarEl.textContent = initials;
            }
            if (avatarModalPreview) {
                avatarModalPreview.style.background = '#2D3748';
                avatarModalPreview.innerHTML = `
                    <svg width="140" height="140" viewBox="0 0 24 24" fill="#64748B" style="opacity: 0.85;">
                        <path d="M12 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm0 2c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z"/>
                    </svg>
                `;
            }
            if (avatarAddBtn) {
                avatarAddBtn.style.display = 'flex';
            }
            if (window.closeModal) {
                window.closeModal('modal-profile-photo');
            } else {
                document.getElementById('modal-profile-photo')?.classList.remove('active');
            }
        }
    });
}
