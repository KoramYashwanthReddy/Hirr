/**
 * Module 50: Candidate Experience Feedback Widget.
 * Privacy-conscious candidate feedback modal allowing applicants to report feedback
 * on discovery, accuracy, transparency, matching, and application workflows.
 */

(function (window, document) {
    'use strict';

    function getBaseUrl() {
        if (window.HIRR_CONFIG && window.HIRR_CONFIG.API_BASE_URL) {
            return window.HIRR_CONFIG.API_BASE_URL;
        }
        const meta = document.querySelector('meta[name="hyrr-api-base-url"]');
        if (meta && meta.content) {
            return meta.content.replace(/\/+$/, '');
        }
        return '';
    }

    const CandidateExperienceFeedback = {
        init(options = {}) {
            this.container = options.container || document.body;
            this.activeJobId = options.jobId || null;
            this.activeStage = options.stage || 'SEARCH';
            this.renderTrigger();
        },

        renderTrigger() {
            if (document.getElementById('cef-trigger-btn')) return;

            const btn = document.createElement('button');
            btn.id = 'cef-trigger-btn';
            btn.className = 'cef-floating-trigger';
            btn.setAttribute('aria-label', 'Provide Feedback on Job Search');
            btn.innerHTML = '<span class="cef-trigger-icon">💬</span> Feedback';
            btn.onclick = () => this.openModal();
            this.container.appendChild(btn);
        },

        openModal(jobId = null, stage = null) {
            if (jobId) this.activeJobId = jobId;
            if (stage) this.activeStage = stage;

            let modal = document.getElementById('cef-modal');
            if (!modal) {
                modal = this.createModalElement();
                document.body.appendChild(modal);
            }
            modal.style.display = 'flex';
            const firstInput = modal.querySelector('select, input');
            if (firstInput) firstInput.focus();
        },

        closeModal() {
            const modal = document.getElementById('cef-modal');
            if (modal) {
                modal.style.display = 'none';
            }
        },

        createModalElement() {
            const overlay = document.createElement('div');
            overlay.id = 'cef-modal';
            overlay.className = 'cef-modal-overlay';
            overlay.style.display = 'none';

            overlay.innerHTML = `
                <div class="cef-modal-card" role="dialog" aria-labelledby="cef-modal-title" aria-modal="true">
                    <div class="cef-modal-header">
                        <h3 id="cef-modal-title">Trusted Job Search Feedback</h3>
                        <button type="button" class="cef-close-btn" id="cef-close-x" aria-label="Close dialog">&times;</button>
                    </div>
                    <form id="cef-feedback-form" class="cef-modal-body">
                        <p class="cef-disclaimer">Help us improve your job search experience. Please do not share private credentials or sensitive personal information.</p>
                        
                        <div class="cef-form-group">
                            <label for="cef-category-select">Feedback Category *</label>
                            <select id="cef-category-select" required>
                                <option value="SEARCH_DISCOVERY">Search & Discovery Quality</option>
                                <option value="TRUST_ACCURACY">Employer / Trust Signal Accuracy</option>
                                <option value="JOB_DETAILS_TRANSPARENCY">Compensation & Details Transparency</option>
                                <option value="MATCHING_RELEVANCE">Candidate Fit & Match Relevance</option>
                                <option value="APPLICATION_PROCESS">Application Submission Workflow</option>
                                <option value="RESPONSE_COMMITMENTS">Recruiter Commitments & Timelines</option>
                                <option value="GENERAL">General Experience</option>
                            </select>
                        </div>

                        <div class="cef-form-group">
                            <label>Rating (1 to 5) *</label>
                            <div class="cef-rating-group" role="radiogroup" aria-label="Experience Rating">
                                <label><input type="radio" name="cef-rating" value="5" checked> ★★★★★ Excellent</label>
                                <label><input type="radio" name="cef-rating" value="4"> ★★★★☆ Good</label>
                                <label><input type="radio" name="cef-rating" value="3"> ★★★☆☆ Fair</label>
                                <label><input type="radio" name="cef-rating" value="2"> ★★☆☆☆ Needs Work</label>
                                <label><input type="radio" name="cef-rating" value="1"> ★☆☆☆☆ Poor</label>
                            </div>
                        </div>

                        <div class="cef-form-group">
                            <label for="cef-comment-input">Optional Comments</label>
                            <textarea id="cef-comment-input" maxlength="1000" rows="3" placeholder="Share specific suggestions or observations..."></textarea>
                            <span class="cef-char-counter"><span id="cef-char-count">0</span>/1000</span>
                        </div>

                        <div id="cef-status-msg" class="cef-status-msg" style="display:none;" role="status"></div>

                        <div class="cef-modal-footer">
                            <button type="button" class="cef-btn cef-btn-secondary" id="cef-cancel-btn">Cancel</button>
                            <button type="submit" class="cef-btn cef-btn-primary" id="cef-submit-btn">Submit Feedback</button>
                        </div>
                    </form>
                </div>
            `;

            // Event Listeners
            overlay.querySelector('#cef-close-x').onclick = () => this.closeModal();
            overlay.querySelector('#cef-cancel-btn').onclick = () => this.closeModal();

            const commentArea = overlay.querySelector('#cef-comment-input');
            const counter = overlay.querySelector('#cef-char-count');
            commentArea.oninput = () => {
                counter.textContent = String(commentArea.value.length);
            };

            const form = overlay.querySelector('#cef-feedback-form');
            form.onsubmit = (e) => {
                e.preventDefault();
                this.handleSubmit(form);
            };

            return overlay;
        },

        async handleSubmit(form) {
            const submitBtn = form.querySelector('#cef-submit-btn');
            const statusMsg = form.querySelector('#cef-status-msg');
            const category = form.querySelector('#cef-category-select').value;
            const ratingRadio = form.querySelector('input[name="cef-rating"]:checked');
            const rating = ratingRadio ? parseInt(ratingRadio.value, 10) : 5;
            const comments = form.querySelector('#cef-comment-input').value.trim();

            submitBtn.disabled = true;
            submitBtn.textContent = 'Submitting...';
            statusMsg.style.display = 'none';

            const payload = {
                category: category,
                rating: rating,
                workflowStage: this.activeStage,
                jobId: this.activeJobId,
                feedbackText: comments.length > 0 ? comments : null
            };

            try {
                const token = localStorage.getItem('token') || localStorage.getItem('jwt');
                const headers = { 'Content-Type': 'application/json' };
                if (token) headers['Authorization'] = `Bearer ${token}`;

                const res = await fetch(`${getBaseUrl()}/api/v1/jobs/feedback/experience`, {
                    method: 'POST',
                    headers: headers,
                    body: JSON.stringify(payload)
                });

                const data = await res.json();
                if (res.ok && data.success) {
                    statusMsg.className = 'cef-status-msg cef-status-success';
                    statusMsg.textContent = 'Thank you! Your feedback has been recorded.';
                    statusMsg.style.display = 'block';
                    setTimeout(() => {
                        this.closeModal();
                        form.reset();
                        submitBtn.disabled = false;
                        submitBtn.textContent = 'Submit Feedback';
                        statusMsg.style.display = 'none';
                    }, 1500);
                } else {
                    throw new Error(data.message || 'Failed to submit feedback');
                }
            } catch (err) {
                statusMsg.className = 'cef-status-msg cef-status-error';
                statusMsg.textContent = err.message || 'Network error occurred. Please try again.';
                statusMsg.style.display = 'block';
                submitBtn.disabled = false;
                submitBtn.textContent = 'Submit Feedback';
            }
        }
    };

    window.CandidateExperienceFeedback = CandidateExperienceFeedback;
})(window, document);

