import { KnowledgeSearchApi } from './search.api.js';

let activeArticleId = null;

document.addEventListener('DOMContentLoaded', async () => {
    initMetrics();
    initSearchForm();
    initContextualPanel();
    initModalEvents();

    // Default search for verification help
    await executeSearch('Why is my company verification still pending?');
    await executeContextualRecs();
});

async function initMetrics() {
    try {
        const metrics = await KnowledgeSearchApi.getMetrics();
        document.getElementById('m-total-searches').textContent = metrics.totalSearches || 0;
        document.getElementById('m-total-helpful').textContent = metrics.totalHelpful || 0;
        document.getElementById('m-total-deflected').textContent = metrics.totalDeflected || 0;
        document.getElementById('m-deflection-rate').textContent = `${metrics.deflectionRatePercentage || 0}%`;
        
        if (metrics.contextDistribution) {
            document.getElementById('m-context-ticket').textContent = metrics.contextDistribution.TICKET_CREATION || 0;
            document.getElementById('m-context-help').textContent = metrics.contextDistribution.HELP_CENTER_SEARCH || 0;
        }
    } catch (e) {
        console.warn('Metrics failed to load:', e);
    }
}

function initSearchForm() {
    const form = document.getElementById('k-search-form');
    const input = document.getElementById('k-search-input');
    const clearBtn = document.getElementById('k-search-clear');
    const categorySelect = document.getElementById('k-category-select');

    form.addEventListener('submit', async (e) => {
        e.preventDefault();
        const query = input.value.trim();
        const categoryId = categorySelect.value;
        if (query.length >= 2) {
            await executeSearch(query, categoryId);
        }
    });

    clearBtn.addEventListener('click', () => {
        input.value = '';
        input.focus();
    });
}

async function executeSearch(query, categoryId = null) {
    const loading = document.getElementById('search-loading');
    const empty = document.getElementById('search-empty');
    const resultsContainer = document.getElementById('search-results-list');
    const countBadge = document.getElementById('results-count-badge');
    const aiBanner = document.getElementById('ai-intent-banner');
    const aiIntentText = document.getElementById('ai-intent-text');

    loading.style.display = 'flex';
    empty.style.display = 'none';
    resultsContainer.innerHTML = '';

    try {
        const res = await KnowledgeSearchApi.searchArticles({
            query: query,
            categoryId: categoryId || null,
            page: 0,
            size: 10
        });

        loading.style.display = 'none';
        countBadge.textContent = `${res.totalResults || 0} results`;

        if (res.aiAssisted && res.extractedIntent) {
            aiBanner.style.display = 'flex';
            aiIntentText.textContent = `Extracted Intent: ${res.extractedIntent}`;
        } else {
            aiBanner.style.display = 'none';
        }

        if (!res.results || res.results.length === 0) {
            empty.style.display = 'block';
            return;
        }

        renderSearchResults(res.results, resultsContainer);
    } catch (err) {
        loading.style.display = 'none';
        empty.style.display = 'block';
        empty.innerHTML = `<p style="color: var(--danger-color, #ff6b6b);">Search error: ${err.message}</p>`;
    }
}

function renderSearchResults(items, container) {
    container.innerHTML = '';
    items.forEach(item => {
        const card = document.createElement('article');
        card.className = 'result-card';
        card.innerHTML = `
            <div class="result-header">
                <span class="category-pill">${item.primaryCategory || 'GENERAL'}</span>
                <span class="score-badge">Relevance ${Math.round(item.relevanceScore * 100)}%</span>
            </div>
            <h3 class="result-title"><a href="#" class="article-link" data-id="${item.articleId}">${escapeHtml(item.title)}</a></h3>
            <p class="result-summary">${escapeHtml(item.summary)}</p>
            <div class="result-footer">
                <span class="match-why"><strong>Why:</strong> ${escapeHtml(item.matchExplanation || 'Topical relevance')}</span>
                <span class="read-time">${item.estimatedReadTimeMinutes || 3} min read</span>
            </div>
        `;

        card.querySelector('.article-link').addEventListener('click', (e) => {
            e.preventDefault();
            openArticleModal(item);
        });

        container.appendChild(card);
    });
}

function initContextualPanel() {
    const btn = document.getElementById('btn-trigger-context');
    const subjectInput = document.getElementById('ctx-subject');
    const descInput = document.getElementById('ctx-desc');

    btn.addEventListener('click', () => {
        executeContextualRecs();
    });

    let debounceTimer;
    const debouncedRefresh = () => {
        clearTimeout(debounceTimer);
        debounceTimer = setTimeout(() => {
            executeContextualRecs();
        }, 500);
    };

    subjectInput.addEventListener('input', debouncedRefresh);
    descInput.addEventListener('input', debouncedRefresh);
}

async function executeContextualRecs() {
    const subject = document.getElementById('ctx-subject').value.trim();
    const desc = document.getElementById('ctx-desc').value.trim();
    const recsList = document.getElementById('recs-list');
    const loading = document.getElementById('recs-loading');

    if (!subject && !desc) return;

    loading.style.display = 'flex';
    try {
        const res = await KnowledgeSearchApi.getRecommendations({
            contextType: 'TICKET_CREATION',
            subject: subject,
            description: desc,
            limit: 4
        });

        loading.style.display = 'none';
        recsList.innerHTML = '';

        if (!res.recommendations || res.recommendations.length === 0) {
            recsList.innerHTML = '<p class="empty-recs">No contextual recommendations found.</p>';
            return;
        }

        res.recommendations.forEach(rec => {
            const item = document.createElement('div');
            item.className = 'rec-item';
            item.innerHTML = `
                <div class="rec-title"><a href="#" class="rec-link" data-id="${rec.articleId}">${escapeHtml(rec.title)}</a></div>
                <div class="rec-why">${escapeHtml(rec.matchExplanation || 'Matches problem keywords')}</div>
            `;
            item.querySelector('.rec-link').addEventListener('click', (e) => {
                e.preventDefault();
                openArticleModal(rec);
            });
            recsList.appendChild(item);
        });
    } catch (err) {
        loading.style.display = 'none';
        console.warn('Contextual recommendation failed:', err);
    }
}

function openArticleModal(article) {
    activeArticleId = article.articleId;
    document.getElementById('modal-article-title').textContent = article.title;
    document.getElementById('modal-category').textContent = article.primaryCategory || 'GENERAL';
    document.getElementById('modal-read-time').textContent = `${article.estimatedReadTimeMinutes || 3} min read`;
    document.getElementById('modal-slug').textContent = `/${article.slug || ''}`;
    document.getElementById('modal-summary').textContent = article.summary || 'Full article contents...';
    document.getElementById('article-modal').style.display = 'flex';
}

function initModalEvents() {
    const modal = document.getElementById('article-modal');
    const closeBtn = document.getElementById('modal-close');

    closeBtn.addEventListener('click', () => {
        modal.style.display = 'none';
    });

    modal.addEventListener('click', (e) => {
        if (e.target === modal) modal.style.display = 'none';
    });

    document.querySelectorAll('.btn-fb').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const type = e.target.getAttribute('data-type');
            if (activeArticleId) {
                await KnowledgeSearchApi.submitFeedback({
                    articleId: activeArticleId,
                    contextType: 'HELP_CENTER_SEARCH',
                    feedbackType: type,
                    rating: type === 'HELPFUL' ? 5 : 2
                });
                alert(`Thank you for your feedback! Recorded as: ${type}`);
                modal.style.display = 'none';
                initMetrics(); // Refresh counters
            }
        });
    });
}

function escapeHtml(str) {
    if (!str) return '';
    const div = document.createElement('div');
    div.textContent = str;
    return div.innerHTML;
}

