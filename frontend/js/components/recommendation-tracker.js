import { apiClient } from '/js/core/api-client.js';

/**
 * Enterprise Recommendation & Impression Tracker.
 * Accurately detects viewport visibility for recommendations using IntersectionObserver,
 * batches impression dispatches, deduplicates in memory, and logs user interactions.
 */
class RecommendationTracker {
    constructor() {
        this.trackedImpressionKeys = new Set();
        this.pendingImpressions = [];
        this.batchTimer = null;
        this.batchIntervalMs = 1500;
        this.maxBatchSize = 10;
        this.observer = null;
        this.initObserver();
    }

    initObserver() {
        if (typeof window === 'undefined' || !('IntersectionObserver' in window)) {
            return;
        }

        this.observer = new IntersectionObserver((entries) => {
            entries.forEach((entry) => {
                if (entry.isIntersecting && entry.intersectionRatio >= 0.5) {
                    const el = entry.target;
                    const category = el.getAttribute('data-rec-category') || 'JOBS';
                    const targetId = el.getAttribute('data-rec-target-id');
                    const position = el.getAttribute('data-rec-position');
                    const trackingId = el.getAttribute('data-rec-tracking-id');
                    const placement = el.getAttribute('data-rec-placement') || 'FEED';

                    if (targetId) {
                        this.queueImpression({
                            category,
                            targetId: parseInt(targetId, 10),
                            position: position !== null ? parseInt(position, 10) : null,
                            trackingId,
                            sourcePlacement: placement
                        });
                        // Once observed, stop observing this DOM node to prevent duplicate counts
                        this.observer.unobserve(el);
                    }
                }
            });
        }, {
            threshold: 0.5 // item must be at least 50% visible in viewport
        });
    }

    /**
     * Observes all recommendation card elements within a container element.
     * Elements must have data-rec-target-id and optionally data-rec-category, data-rec-position, data-rec-tracking-id.
     */
    observeElements(container) {
        if (!this.observer || !container) return;
        const items = container.querySelectorAll('[data-rec-target-id]');
        items.forEach((item) => {
            const key = `${item.getAttribute('data-rec-category') || 'JOBS'}:${item.getAttribute('data-rec-target-id')}`;
            if (!this.trackedImpressionKeys.has(key)) {
                this.observer.observe(item);
            }
        });
    }

    /**
     * Queues an impression with deduplication and scheduled batch flush.
     */
    queueImpression(item) {
        const idempotencyKey = `${item.category}:${item.targetId}:${item.trackingId || 'default'}`;
        if (this.trackedImpressionKeys.has(idempotencyKey)) {
            return;
        }
        this.trackedImpressionKeys.add(idempotencyKey);

        this.pendingImpressions.push({
            category: item.category,
            targetId: item.targetId,
            trackingId: item.trackingId,
            position: item.position,
            sourcePlacement: item.sourcePlacement,
            idempotencyKey
        });

        if (this.pendingImpressions.length >= this.maxBatchSize) {
            this.flushImpressions();
        } else if (!this.batchTimer) {
            this.batchTimer = setTimeout(() => this.flushImpressions(), this.batchIntervalMs);
        }
    }

    /**
     * Flushes buffered impressions to the backend in a single batch request.
     */
    async flushImpressions() {
        if (this.batchTimer) {
            clearTimeout(this.batchTimer);
            this.batchTimer = null;
        }

        if (this.pendingImpressions.length === 0) return;

        const toSend = [...this.pendingImpressions];
        this.pendingImpressions = [];

        try {
            await apiClient.request('/api/v1/recommendations/tracking/impressions/batch', {
                method: 'POST',
                body: {
                    impressions: toSend,
                    batchId: `batch-${Date.now()}`,
                    sourcePlacement: 'VIEWPORT_OBSERVER'
                }
            });
        } catch (err) {
            console.debug('Failed to flush recommendation impressions batch (non-fatal):', err.message);
        }
    }

    /**
     * Explicitly records an interactive click or view engagement on a recommendation.
     */
    async trackClick(category, targetId, position = null, trackingId = null, placement = 'CARD_CLICK') {
        try {
            const categoryPrefixMap = {
                'JOBS': 'JOB',
                'SIMILAR_JOBS': 'JOB',
                'COMPANIES': 'COMPANY',
                'PEOPLE': 'PEOPLE',
                'SKILLS': 'SKILL',
                'CAREER_GROWTH': 'CAREER_GROWTH'
            };
            const prefix = categoryPrefixMap[category] || category;
            const activityType = `${prefix}_RECOMMENDATION_CLICKED`;
            const idempotencyKey = `click:${category}:${targetId}:${Date.now()}`;
            return await apiClient.request('/api/v1/recommendations/tracking/activities', {
                method: 'POST',
                body: {
                    activityType,
                    category,
                    targetId: parseInt(targetId, 10),
                    position: position !== null ? parseInt(position, 10) : null,
                    trackingId,
                    sourcePlacement: placement,
                    idempotencyKey
                }
            });
        } catch (err) {
            console.debug('Non-fatal: failed to track recommendation click:', err.message);
        }
    }

    /**
     * Records a business conversion or feedback event (e.g. JOB_SAVED, RECOMMENDATION_DISMISSED).
     */
    async trackBusinessAction(activityType, category, targetId, trackingId = null, metadata = null) {
        try {
            const idempotencyKey = `action:${activityType}:${category}:${targetId}:${Date.now()}`;
            return await apiClient.request('/api/v1/recommendations/tracking/activities', {
                method: 'POST',
                body: {
                    activityType,
                    category,
                    targetId: parseInt(targetId, 10),
                    trackingId,
                    metadata: metadata ? JSON.stringify(metadata) : null,
                    idempotencyKey
                }
            });
        } catch (err) {
            console.debug('Non-fatal: failed to track business action:', err.message);
        }
    }
}

export const recommendationTracker = new RecommendationTracker();
