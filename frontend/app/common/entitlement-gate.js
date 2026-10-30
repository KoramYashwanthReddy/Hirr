/**
 * HirrApp Enterprise Entitlement & Dynamic Feature Gating Utility (Module 58)
 * Connects frontend views directly to authoritative subscription entitlements and quotas.
 */
(function(window) {
    'use strict';

    const CACHE_KEY_PREFIX = 'hyrrapp_entitlements_';
    const CACHE_TTL_MS = 60 * 1000; // 1 minute local cache

    class EntitlementGateService {
        constructor() {
            this.summary = null;
            this.listeners = [];
            this.isLoading = false;
        }

        /**
         * Resolves the current principal's entitlement summary from backend.
         * @param {number|null} companyId Target company ID (optional for recruiter/company scope)
         * @param {string|null} audience 'INDIVIDUAL_USER' | 'COMPANY' (optional)
         * @param {boolean} forceRefresh Force network fetch bypassing TTL cache
         * @returns {Promise<Object>} EntitlementResolutionSummaryDto
         */
        async loadEntitlements(companyId = null, audience = null, forceRefresh = false) {
            const cacheKey = CACHE_KEY_PREFIX + (companyId || 'individual') + '_' + (audience || 'auto');

            if (!forceRefresh) {
                const cached = this._getFromCache(cacheKey);
                if (cached) {
                    this.summary = cached;
                    this._notifyLoaded();
                    return cached;
                }
            }

            this.isLoading = true;
            try {
                const params = new URLSearchParams();
                if (companyId) params.append('companyId', companyId);
                if (audience) params.append('audience', audience);

                const token = localStorage.getItem('token') || sessionStorage.getItem('token');
                const headers = { 'Content-Type': 'application/json' };
                if (token) headers['Authorization'] = 'Bearer ' + token;

                const response = await fetch('/api/v1/features/runtime/summary?' + params.toString(), {
                    method: 'GET',
                    headers: headers
                });

                if (!response.ok) {
                    throw new Error('Failed to fetch entitlement summary: ' + response.statusText);
                }

                const json = await response.json();
                const data = json.data || json;
                this.summary = data;
                this._saveToCache(cacheKey, data);
                this._notifyLoaded();
                return data;
            } catch (err) {
                console.error('[EntitlementGate] Error loading entitlements:', err);
                return this.summary || {};
            } finally {
                this.isLoading = false;
            }
        }

        /**
         * Checks whether a feature is permitted under the current plan.
         * @param {string} featureKey e.g. 'candidate.applications.submission', 'AI_RESUME_INSIGHTS'
         * @returns {boolean}
         */
        isFeatureEnabled(featureKey) {
            if (!this.summary || !this.summary.featuresIncluded) {
                return false;
            }
            // Platform admin bypass
            if (this.summary.administrativeBypass) {
                return true;
            }
            // Mandatory invariant
            if (featureKey === 'platform.auth.basic' || featureKey === 'platform.auth.mfa') {
                return true;
            }
            return Boolean(this.summary.featuresIncluded[featureKey]);
        }

        /**
         * Returns remaining numeric capacity for a feature.
         * @param {string} featureKey e.g. 'candidate.applications.active_concurrency'
         * @returns {number} Integer >= 0, or Infinity for unlimited (-1)
         */
        getRemainingCapacity(featureKey) {
            if (!this.summary || !this.summary.remainingUsage) {
                return 0;
            }
            if (this.summary.administrativeBypass) {
                return Infinity;
            }
            const rem = this.summary.remainingUsage[featureKey];
            if (rem === undefined || rem === null) {
                return Infinity;
            }
            return rem === -1 ? Infinity : Math.max(0, Number(rem));
        }

        /**
         * Returns total configured quota limit.
         * @param {string} featureKey
         * @returns {number}
         */
        getNumericLimit(featureKey) {
            if (!this.summary || !this.summary.numericLimits) {
                return 0;
            }
            if (this.summary.administrativeBypass) {
                return Infinity;
            }
            const lim = this.summary.numericLimits[featureKey];
            if (lim === undefined || lim === null) {
                return Infinity;
            }
            return lim === -1 ? Infinity : Number(lim);
        }

        /**
         * Returns current usage for a feature.
         * @param {string} featureKey
         * @returns {number}
         */
        getCurrentUsage(featureKey) {
            if (!this.summary || !this.summary.currentUsage) {
                return 0;
            }
            const cur = this.summary.currentUsage[featureKey];
            return cur !== undefined && cur !== null ? Number(cur) : 0;
        }

        /**
         * Returns reason why a feature is unavailable, if any.
         * @param {string} featureKey
         * @returns {string|null}
         */
        getUnavailableReason(featureKey) {
            if (!this.summary || !this.summary.unavailableReasons) {
                return null;
            }
            return this.summary.unavailableReasons[featureKey] || null;
        }

        /**
         * Scans the DOM and applies automatic gating based on data attributes:
         * - data-feature-gate="<featureKey>" (hides or disables locked features)
         * - data-quota-gate="<featureKey>" (disables actions if quota is exhausted)
         * - data-quota-display="<featureKey>" (populates text with remaining / limit)
         * @param {HTMLElement|Document} root
         */
        applyGatingToDom(root = document) {
            if (!this.summary) return;

            // 1. Boolean Feature Gates
            const gatedElements = root.querySelectorAll('[data-feature-gate]');
            gatedElements.forEach(el => {
                const featureKey = el.getAttribute('data-feature-gate');
                const isEnabled = this.isFeatureEnabled(featureKey);
                const behavior = el.getAttribute('data-gate-behavior') || 'hide'; // 'hide' | 'disable' | 'lock-badge'

                if (!isEnabled) {
                    if (behavior === 'hide') {
                        el.style.display = 'none';
                        el.setAttribute('aria-hidden', 'true');
                    } else if (behavior === 'disable') {
                        el.setAttribute('disabled', 'true');
                        el.classList.add('feature-disabled');
                        el.setAttribute('title', 'Feature locked under current subscription plan');
                    } else if (behavior === 'lock-badge') {
                        el.classList.add('feature-locked-pro');
                        el.style.pointerEvents = 'none';
                        el.style.opacity = '0.6';
                    }
                } else {
                    if (behavior === 'hide') {
                        el.style.display = '';
                        el.removeAttribute('aria-hidden');
                    } else if (behavior === 'disable') {
                        el.removeAttribute('disabled');
                        el.classList.remove('feature-disabled');
                    }
                }
            });

            // 2. Numeric Quota Gates
            const quotaElements = root.querySelectorAll('[data-quota-gate]');
            quotaElements.forEach(el => {
                const featureKey = el.getAttribute('data-quota-gate');
                const remaining = this.getRemainingCapacity(featureKey);

                if (remaining <= 0) {
                    el.setAttribute('disabled', 'true');
                    el.classList.add('quota-exhausted');
                    el.setAttribute('title', 'Quota limit reached. Upgrade your plan to unlock more.');
                } else {
                    el.removeAttribute('disabled');
                    el.classList.remove('quota-exhausted');
                }
            });

            // 3. Dynamic Quota Counter Displays
            const displayElements = root.querySelectorAll('[data-quota-display]');
            displayElements.forEach(el => {
                const featureKey = el.getAttribute('data-quota-display');
                const format = el.getAttribute('data-quota-format') || 'remaining'; // 'remaining' | 'used-of-total' | 'ratio'
                const remaining = this.getRemainingCapacity(featureKey);
                const limit = this.getNumericLimit(featureKey);
                const used = this.getCurrentUsage(featureKey);

                const limitStr = limit === Infinity ? 'Unlimited' : limit;
                const remStr = remaining === Infinity ? 'Unlimited' : remaining;

                if (format === 'remaining') {
                    el.textContent = String(remStr);
                } else if (format === 'used-of-total') {
                    el.textContent = `${used} / ${limitStr}`;
                } else if (format === 'ratio') {
                    el.textContent = `${remStr} remaining of ${limitStr}`;
                }
            });
        }

        onLoaded(callback) {
            if (typeof callback === 'function') {
                this.listeners.push(callback);
                if (this.summary) {
                    callback(this.summary);
                }
            }
        }

        _notifyLoaded() {
            this.listeners.forEach(fn => {
                try { fn(this.summary); } catch (e) { console.error(e); }
            });
            window.dispatchEvent(new CustomEvent('entitlements:loaded', { detail: this.summary }));
        }

        _getFromCache(key) {
            try {
                const item = localStorage.getItem(key);
                if (!item) return null;
                const parsed = JSON.parse(item);
                if (Date.now() - parsed.timestamp > CACHE_TTL_MS) {
                    localStorage.removeItem(key);
                    return null;
                }
                return parsed.data;
            } catch (e) {
                return null;
            }
        }

        _saveToCache(key, data) {
            try {
                localStorage.setItem(key, JSON.stringify({
                    timestamp: Date.now(),
                    data: data
                }));
            } catch (e) {}
        }
    }

    window.EntitlementGate = new EntitlementGateService();

    // Auto-apply on DOM ready if auto-attribute is present
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', () => {
            if (document.querySelector('[data-feature-gate], [data-quota-gate]')) {
                window.EntitlementGate.loadEntitlements().then(() => {
                    window.EntitlementGate.applyGatingToDom();
                });
            }
        });
    } else {
        if (document.querySelector('[data-feature-gate], [data-quota-gate]')) {
            window.EntitlementGate.loadEntitlements().then(() => {
                window.EntitlementGate.applyGatingToDom();
            });
        }
    }

})(window);

