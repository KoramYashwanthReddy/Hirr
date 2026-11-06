/**
 * HirrApp Resume Document Ingestion & Management API Client
 * Enterprise Resume Intelligence & Profile Enrichment — Module 02
 */

export class ResumeUploadApi {
    constructor(baseUrl = '') {
        this.baseUrl = baseUrl;
    }

    getAuthHeaders() {
        const token = (typeof localStorage !== 'undefined')
            ? (localStorage.getItem('hyrr_access_token') ||
               localStorage.getItem('auth_token') ||
               localStorage.getItem('token') || '')
            : '';
        return token ? { 'Authorization': `Bearer ${token}` } : {};
    }

    async getIngestionConfig() {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/resumes/config`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            throw new Error(`Failed to load ingestion config (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async listResumes() {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch resumes (${response.status})`);
        }
        const json = await response.json();
        return json.data || [];
    }

    async getResume(id) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${id}`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch resume (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeVersions(id) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${id}/versions`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch version history (${response.status})`);
        }
        const json = await response.json();
        return json.data || [];
    }

    uploadResume({ file, description, isPrimary = false, onProgress, abortSignal }) {
        return new Promise((resolve, reject) => {
            const xhr = new XMLHttpRequest();
            xhr.open('POST', `${this.baseUrl}/api/v1/candidates/me/resumes`);

            const auth = this.getAuthHeaders();
            if (auth.Authorization) {
                xhr.setRequestHeader('Authorization', auth.Authorization);
            }
            xhr.setRequestHeader('Accept', 'application/json');

            if (xhr.upload && onProgress) {
                xhr.upload.onprogress = (event) => {
                    if (event.lengthComputable) {
                        const percent = Math.round((event.loaded / event.total) * 100);
                        onProgress(percent, event.loaded, event.total);
                    }
                };
            }

            if (abortSignal) {
                abortSignal.addEventListener('abort', () => {
                    xhr.abort();
                    reject(new DOMException('Upload aborted by user', 'AbortError'));
                });
            }

            xhr.onload = () => {
                let responseJson = {};
                try {
                    responseJson = JSON.parse(xhr.responseText || '{}');
                } catch (e) {
                    // non-json response
                }

                if (xhr.status >= 200 && xhr.status < 300) {
                    resolve(responseJson.data || responseJson);
                } else if (xhr.status === 503) {
                    reject(new Error(responseJson.message || 'Security scanning service unavailable. Please retry shortly.'));
                } else {
                    reject(new Error(responseJson.message || `Upload failed with status code ${xhr.status}`));
                }
            };

            xhr.onerror = () => {
                reject(new Error('Network error occurred during document upload'));
            };

            const formData = new FormData();
            formData.append('file', file);
            if (description && description.trim()) {
                formData.append('description', description.trim());
            }
            if (isPrimary) {
                formData.append('isPrimary', 'true');
            }

            xhr.send(formData);
        });
    }

    uploadResumeVersion({ parentResumeId, file, description, onProgress, abortSignal }) {
        return new Promise((resolve, reject) => {
            const xhr = new XMLHttpRequest();
            xhr.open('POST', `${this.baseUrl}/api/v1/candidates/me/resumes/${parentResumeId}/version`);

            const auth = this.getAuthHeaders();
            if (auth.Authorization) {
                xhr.setRequestHeader('Authorization', auth.Authorization);
            }
            xhr.setRequestHeader('Accept', 'application/json');

            if (xhr.upload && onProgress) {
                xhr.upload.onprogress = (event) => {
                    if (event.lengthComputable) {
                        const percent = Math.round((event.loaded / event.total) * 100);
                        onProgress(percent, event.loaded, event.total);
                    }
                };
            }

            if (abortSignal) {
                abortSignal.addEventListener('abort', () => {
                    xhr.abort();
                    reject(new DOMException('Upload aborted by user', 'AbortError'));
                });
            }

            xhr.onload = () => {
                let responseJson = {};
                try {
                    responseJson = JSON.parse(xhr.responseText || '{}');
                } catch (e) {
                    // non-json
                }

                if (xhr.status >= 200 && xhr.status < 300) {
                    resolve(responseJson.data || responseJson);
                } else if (xhr.status === 503) {
                    reject(new Error(responseJson.message || 'Security scanning service unavailable. Please retry shortly.'));
                } else {
                    reject(new Error(responseJson.message || `Version upload failed with status code ${xhr.status}`));
                }
            };

            xhr.onerror = () => {
                reject(new Error('Network error occurred during version upload'));
            };

            const formData = new FormData();
            formData.append('file', file);
            if (description && description.trim()) {
                formData.append('description', description.trim());
            }

            xhr.send(formData);
        });
    }

    async setDefaultResume(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/default`, {
            method: 'PUT',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || 'Failed to set default resume');
        }
        return await response.json();
    }

    async deleteResume(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}`, {
            method: 'DELETE',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || 'Failed to deactivate resume');
        }
        return await response.json();
    }

    async createShareLink(resumeId, durationMinutes = 60) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/share?durationMinutes=${durationMinutes}`, {
            method: 'POST',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || 'Failed to create share link');
        }
        const json = await response.json();
        return json.data;
    }

    async revokeShareLink(resumeId, token) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/share/${token}`, {
            method: 'DELETE',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || 'Failed to revoke share link');
        }
        return await response.json();
    }

    async extractResumeText(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/extract`, {
            method: 'POST',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to extract resume text (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeExtraction(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/extraction`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch extraction result (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getNormalizedResumeText(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/normalized-text`, {
            method: 'GET',
            headers: {
                'Accept': 'text/plain',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            throw new Error(`Failed to fetch normalized text (${response.status})`);
        }
        return await response.text();
    }

    async getResumeVersions(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/versions`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch version history (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeVersion(resumeId, versionNumber) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/versions/${versionNumber}`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch version ${versionNumber} (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeVersionParsing(resumeId, versionNumber) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/versions/${versionNumber}/parsing-result`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch parsing result (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async replaceResume({ parentResumeId, file, description, onProgress, abortSignal }) {
        return new Promise((resolve, reject) => {
            const xhr = new XMLHttpRequest();
            xhr.open('POST', `${this.baseUrl}/api/v1/candidates/me/resumes/${parentResumeId}/replace`);

            const auth = this.getAuthHeaders();
            if (auth.Authorization) {
                xhr.setRequestHeader('Authorization', auth.Authorization);
            }
            xhr.setRequestHeader('Accept', 'application/json');

            if (xhr.upload && onProgress) {
                xhr.upload.onprogress = (event) => {
                    if (event.lengthComputable) {
                        const percent = Math.round((event.loaded / event.total) * 100);
                        onProgress(percent, event.loaded, event.total);
                    }
                };
            }

            if (abortSignal) {
                abortSignal.addEventListener('abort', () => {
                    xhr.abort();
                    reject(new DOMException('Replacement upload aborted by user', 'AbortError'));
                });
            }

            xhr.onload = () => {
                let responseJson = {};
                try {
                    responseJson = JSON.parse(xhr.responseText || '{}');
                } catch (e) {
                    // non-json
                }

                if (xhr.status >= 200 && xhr.status < 300) {
                    resolve(responseJson.data || responseJson);
                } else {
                    reject(new Error(responseJson.message || `Replacement failed with status ${xhr.status}`));
                }
            };

            xhr.onerror = () => {
                reject(new Error('Network error during replacement upload'));
            };

            const formData = new FormData();
            formData.append('file', file);
            if (description && description.trim()) {
                formData.append('description', description.trim());
            }

            xhr.send(formData);
        });
    }

    async getResumeVersionAudits(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/audits`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch audit history (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeLayout(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/layout`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch resume layout (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeVersionLayout(resumeId, versionNumber) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/versions/${versionNumber}/layout`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch version layout (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async adaptResumeLayout(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/adapt-layout`, {
            method: 'POST',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to adapt resume layout (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeSections(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/sections`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch resume sections (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeVersionSections(resumeId, versionNumber) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/versions/${versionNumber}/sections`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch version sections (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async recognizeResumeSections(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/recognize-sections`, {
            method: 'POST',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to recognize resume sections (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeContact(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/contact`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch resume contact details (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeVersionContact(resumeId, versionNumber) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/versions/${versionNumber}/contact`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch version contact details (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async extractResumeContact(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/extract-contact`, {
            method: 'POST',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to extract resume contact details (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeExperience(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/experience`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch resume employment history (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeVersionExperience(resumeId, versionNumber) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/versions/${versionNumber}/experience`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch version employment history (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async extractResumeExperience(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/extract-experience`, {
            method: 'POST',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to extract resume employment history (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeQualifications(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/qualifications`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch resume qualifications (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeVersionQualifications(resumeId, versionNumber) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/versions/${versionNumber}/qualifications`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch version qualifications (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async extractResumeQualifications(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/extract-qualifications`, {
            method: 'POST',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to extract resume qualifications (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeSkills(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/skills`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch resume skills (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeVersionSkills(resumeId, versionNumber) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/versions/${versionNumber}/skills`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch version skills (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async canonicalizeResumeSkills(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/canonicalize-skills`, {
            method: 'POST',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to canonicalize resume skills (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeTimeline(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/timeline`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch resume timeline (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeVersionTimeline(resumeId, versionNumber) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/versions/${versionNumber}/timeline`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch version timeline (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async calculateResumeTimeline(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/timeline/calculate`, {
            method: 'POST',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to calculate resume timeline (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeQualityAssessment(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/quality-assessment`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch quality assessment (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeVersionQualityAssessment(resumeId, versionNumber) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/versions/${versionNumber}/quality-assessment`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch version quality assessment (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async recalculateResumeQualityAssessment(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/quality-assessment/recalculate`, {
            method: 'POST',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to recalculate quality assessment (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeExtractionProvenance(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/provenance`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch extraction provenance (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeVersionExtractionProvenance(resumeId, versionNumber) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/versions/${versionNumber}/provenance`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch version extraction provenance (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async recalculateResumeExtractionProvenance(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/provenance/recalculate`, {
            method: 'POST',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to recalculate extraction provenance (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    /* =========================================================================
     * MODULE 14: ASYNCHRONOUS PROCESSING, EVENT ORCHESTRATION & FAILURE RECOVERY
     * ========================================================================= */

    async startResumeProcessingJob(resumeId, workflowType = 'STANDARD_PIPELINE') {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/processing-jobs?workflowType=${encodeURIComponent(workflowType)}`, {
            method: 'POST',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to start processing job (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getLatestResumeProcessingJob(resumeId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/resumes/${resumeId}/processing-job`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch latest processing job (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeProcessingJob(jobId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/processing-jobs/${jobId}`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch processing job (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async getResumeProcessingStages(jobId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/processing-jobs/${jobId}/stages`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch processing stages (${response.status})`);
        }
        const json = await response.json();
        return json.data || [];
    }

    async getResumeProcessingAttempts(jobId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/processing-jobs/${jobId}/attempts`, {
            method: 'GET',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to fetch processing attempts (${response.status})`);
        }
        const json = await response.json();
        return json.data || [];
    }

    async retryResumeProcessingJob(jobId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/processing-jobs/${jobId}/retry`, {
            method: 'POST',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to retry processing job (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }

    async cancelResumeProcessingJob(jobId) {
        const response = await fetch(`${this.baseUrl}/api/v1/candidates/me/processing-jobs/${jobId}/cancel`, {
            method: 'POST',
            headers: {
                'Accept': 'application/json',
                ...this.getAuthHeaders()
            }
        });
        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || `Failed to cancel processing job (${response.status})`);
        }
        const json = await response.json();
        return json.data;
    }
}

export const resumeUploadApi = new ResumeUploadApi();

