/**
 * Edit Photo Modal (Image Editor Component) Logic
 */
import { profileApi } from '../profile.api.js';
import { storage } from '/js/core/storage.js';

let currentZoom = 1;
let currentRotate = 0;
let currentFlipH = 1;
let currentFlipV = 1;
let currentFilter = 'none';
let currentBrightness = 100;
let currentContrast = 100;
let activeTarget = 'avatar';

export function applyEditorTransform() {
    const previewEl = document.getElementById('pf-edit-image-preview-el');
    if (previewEl) {
        previewEl.style.transform = `scale(${currentZoom}) rotate(${currentRotate}deg) scaleX(${currentFlipH}) scaleY(${currentFlipV})`;
        
        let filterStr = currentFilter !== 'none' ? currentFilter : '';
        if (currentBrightness !== 100) filterStr += ` brightness(${currentBrightness}%)`;
        if (currentContrast !== 100) filterStr += ` contrast(${currentContrast}%)`;

        previewEl.style.filter = filterStr.trim() || 'none';
    }
}

export function openEditPhotoModal(target = 'avatar') {
    activeTarget = target;
    const editorPreview = document.getElementById('pf-edit-image-preview-el');
    const circleMask = document.querySelector('.pf-crop-circle-mask');
    const viewportWrap = document.querySelector('.pf-crop-viewport-wrap');
    const modalTitle = document.querySelector('#modal-edit-image .pf-edit-image-header h3');

    if (modalTitle) {
        modalTitle.textContent = target === 'avatar' ? 'Edit photo' : 'Edit cover image';
    }

    if (viewportWrap) {
        if (target === 'banner') {
            viewportWrap.style.width = '480px';
            viewportWrap.style.height = '140px';
        } else {
            viewportWrap.style.width = '340px';
            viewportWrap.style.height = '340px';
        }
    }

    if (circleMask) {
        circleMask.style.borderRadius = target === 'avatar' ? '50%' : '8px';
    }
    
    if (target === 'avatar') {
        const avatarEl = document.getElementById('pf-avatar');
        if (avatarEl && editorPreview) {
            editorPreview.style.background = avatarEl.style.background || '#1E293B';
        }
    } else {
        const bannerImg = document.getElementById('pf-hero-banner-img-el') || document.getElementById('pf-hero-banner-el');
        if (bannerImg && editorPreview) {
            editorPreview.style.background = bannerImg.style.background || 'linear-gradient(135deg, #0A66C2 0%, #004182 100%)';
        }
    }

    // Reset controls
    currentZoom = 1;
    currentRotate = 0;
    currentFlipH = 1;
    currentFlipV = 1;
    currentFilter = 'none';
    currentBrightness = 100;
    currentContrast = 100;

    const zoomSlider = document.getElementById('slider-zoom');
    const rotateSlider = document.getElementById('slider-rotate');
    const brightnessSlider = document.getElementById('slider-brightness');
    const contrastSlider = document.getElementById('slider-contrast');

    if (zoomSlider) zoomSlider.value = 1;
    if (rotateSlider) rotateSlider.value = 0;
    if (brightnessSlider) brightnessSlider.value = 100;
    if (contrastSlider) contrastSlider.value = 100;

    document.querySelectorAll('.pf-filter-chip').forEach(c => c.classList.remove('active'));
    document.querySelector('.pf-filter-chip[data-filter="none"]')?.classList.add('active');

    applyEditorTransform();

    if (window.openModal) {
        window.openModal('modal-edit-image');
    } else {
        document.getElementById('modal-edit-image')?.classList.add('active');
    }
}

function extractUrlFromBg(bgStr) {
    if (!bgStr) return '';
    const match = bgStr.match(/url\(['"]?(.*?)['"]?\)/i);
    return match ? match[1] : bgStr;
}

async function bakeEditedImage(imgSrc, zoom = 1, rotateDeg = 0, flipH = 1, flipV = 1, filterStr = 'none', isBanner = false) {
    return new Promise((resolve) => {
        if (!imgSrc || imgSrc === 'none') {
            resolve(imgSrc);
            return;
        }

        const cleanUrl = extractUrlFromBg(imgSrc);
        if (!cleanUrl || cleanUrl === 'none' || cleanUrl.startsWith('linear-gradient')) {
            resolve(imgSrc);
            return;
        }

        const img = new Image();
        img.crossOrigin = 'anonymous';
        img.onload = () => {
            try {
                const canvas = document.createElement('canvas');
                let targetW = 600;
                let targetH = isBanner ? 240 : 600;

                canvas.width = targetW;
                canvas.height = targetH;
                const ctx = canvas.getContext('2d');

                ctx.clearRect(0, 0, targetW, targetH);
                ctx.save();
                ctx.translate(targetW / 2, targetH / 2);

                if (rotateDeg !== 0) {
                    ctx.rotate((rotateDeg * Math.PI) / 180);
                }

                const normRotate = Math.abs(rotateDeg % 180);
                const isSwapped = normRotate === 90;
                const origW = img.width || targetW;
                const origH = img.height || targetH;
                const effW = isSwapped ? origH : origW;
                const effH = isSwapped ? origW : origH;

                const coverScale = Math.max(targetW / effW, targetH / effH);
                const scaleX = coverScale * zoom * flipH;
                const scaleY = coverScale * zoom * flipV;

                ctx.scale(scaleX, scaleY);

                if (filterStr && filterStr !== 'none') {
                    ctx.filter = filterStr;
                }

                ctx.drawImage(img, -origW / 2, -origH / 2, origW, origH);
                ctx.restore();

                const bakedDataUrl = canvas.toDataURL('image/jpeg', 0.92);
                resolve(bakedDataUrl);
            } catch (err) {
                console.warn('[Image Editor] Canvas baking fallback:', err);
                resolve(cleanUrl);
            }
        };

        img.onerror = () => {
            resolve(cleanUrl);
        };

        img.src = cleanUrl;
    });
}

export function initEditPhotoModal() {
    // 1. Tab Switching
    document.querySelectorAll('.pf-edit-tab').forEach(tabBtn => {
        tabBtn.addEventListener('click', () => {
            const targetTab = tabBtn.getAttribute('data-tab');
            document.querySelectorAll('.pf-edit-tab').forEach(b => b.classList.remove('active'));
            tabBtn.classList.add('active');

            document.querySelectorAll('.pf-tab-panel').forEach(panel => {
                panel.style.display = 'none';
                panel.classList.remove('active');
            });

            const targetPanel = document.getElementById(`tab-panel-${targetTab}`);
            if (targetPanel) {
                targetPanel.style.display = 'block';
                targetPanel.classList.add('active');
            }
        });
    });

    // 2. Toolbar Tools
    document.getElementById('btn-tool-rotate-cw')?.addEventListener('click', () => {
        currentRotate = (currentRotate + 90) % 360;
        const rotateSlider = document.getElementById('slider-rotate');
        if (rotateSlider) rotateSlider.value = currentRotate;
        applyEditorTransform();
    });

    document.getElementById('btn-tool-rotate-ccw')?.addEventListener('click', () => {
        currentRotate = (currentRotate - 90) % 360;
        const rotateSlider = document.getElementById('slider-rotate');
        if (rotateSlider) rotateSlider.value = currentRotate;
        applyEditorTransform();
    });

    document.getElementById('btn-tool-flip-h')?.addEventListener('click', () => {
        currentFlipH = currentFlipH === 1 ? -1 : 1;
        applyEditorTransform();
    });

    document.getElementById('btn-tool-flip-v')?.addEventListener('click', () => {
        currentFlipV = currentFlipV === 1 ? -1 : 1;
        applyEditorTransform();
    });

    // 3. Sliders
    document.getElementById('slider-zoom')?.addEventListener('input', (e) => {
        currentZoom = parseFloat(e.target.value);
        applyEditorTransform();
    });

    document.getElementById('slider-rotate')?.addEventListener('input', (e) => {
        currentRotate = parseInt(e.target.value, 10);
        applyEditorTransform();
    });

    document.getElementById('slider-brightness')?.addEventListener('input', (e) => {
        currentBrightness = parseInt(e.target.value, 10);
        applyEditorTransform();
    });

    document.getElementById('slider-contrast')?.addEventListener('input', (e) => {
        currentContrast = parseInt(e.target.value, 10);
        applyEditorTransform();
    });

    // 4. Filters
    document.querySelectorAll('.pf-filter-chip').forEach(chip => {
        chip.addEventListener('click', () => {
            document.querySelectorAll('.pf-filter-chip').forEach(c => c.classList.remove('active'));
            chip.classList.add('active');
            currentFilter = chip.getAttribute('data-filter') || 'none';
            applyEditorTransform();
        });
    });

    // 5. Save Changes
    document.getElementById('btn-save-image-edits')?.addEventListener('click', async () => {
        const editorPreview = document.getElementById('pf-edit-image-preview-el');
        const rawBg = editorPreview ? editorPreview.style.background : null;

        let filterStr = currentFilter !== 'none' ? currentFilter : '';
        if (currentBrightness !== 100) filterStr += ` brightness(${currentBrightness}%)`;
        if (currentContrast !== 100) filterStr += ` contrast(${currentContrast}%)`;

        const isBannerTarget = activeTarget === 'banner';

        // Bake filters and transforms into permanent image pixel data URL
        const finalBg = await bakeEditedImage(
            rawBg,
            currentZoom,
            currentRotate,
            currentFlipH,
            currentFlipV,
            filterStr.trim(),
            isBannerTarget
        );

        if (activeTarget === 'avatar') {
            const avatarEl = document.getElementById('pf-avatar');
            const avatarModalPreview = document.getElementById('pf-avatar-modal-preview');

            const cssBg = (finalBg.startsWith('data:') || finalBg.startsWith('http') || finalBg.startsWith('/'))
                ? `url('${finalBg}') center/cover no-repeat` : finalBg;

            if (avatarEl) {
                avatarEl.style.background = cssBg;
                avatarEl.style.transform = 'none';
                avatarEl.style.filter = 'none';
                avatarEl.textContent = '';
            }
            if (avatarModalPreview) {
                avatarModalPreview.style.background = cssBg;
                avatarModalPreview.style.transform = 'none';
                avatarModalPreview.style.filter = 'none';
                avatarModalPreview.innerHTML = '';
            }

            if (finalBg) {
                try {
                    const res = await profileApi.updateProfilePhoto(finalBg);
                    if (res && res.data) storage.setUser(res.data);
                } catch (err) {
                    console.warn('[Profile] Failed to save profile photo edits:', err);
                }
            }
        } else if (activeTarget === 'banner') {
            const bannerImg = document.getElementById('pf-hero-banner-img-el') || document.getElementById('pf-hero-banner-el');
            const coverModalPreview = document.getElementById('pf-cover-modal-preview-el');

            const cssBg = (finalBg.startsWith('data:') || finalBg.startsWith('http') || finalBg.startsWith('/'))
                ? `url('${finalBg}') center/cover no-repeat` : finalBg;

            if (bannerImg) {
                bannerImg.style.background = cssBg;
                bannerImg.style.transform = 'none';
                bannerImg.style.filter = 'none';
            }
            if (coverModalPreview) {
                coverModalPreview.style.background = cssBg;
                coverModalPreview.style.transform = 'none';
                coverModalPreview.style.filter = 'none';
            }

            if (finalBg) {
                try {
                    const res = await profileApi.updateCoverPhoto(finalBg);
                    if (res && res.data) storage.setUser(res.data);
                } catch (err) {
                    console.warn('[Profile] Failed to save cover photo edits:', err);
                }
            }
        }

        if (window.closeModal) {
            window.closeModal('modal-edit-image');
        } else {
            document.getElementById('modal-edit-image')?.classList.remove('active');
        }
    });
}
