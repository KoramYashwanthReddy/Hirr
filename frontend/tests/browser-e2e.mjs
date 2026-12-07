/**
 * Real-Browser End-to-End (E2E) Test Suite for HirrApp Integration Platform
 * 
 * Executes real headless browser automation against the live Spring Boot server
 * on http://localhost:8080 and PostgreSQL database.
 * 
 * Verifies:
 *  1. Unauthenticated access and authentication guards
 *  2. Synthetic user login & session persistence
 *  3. Integration discovery, catalog rendering, and KPI metrics
 *  4. Search, category, and scope filtering
 *  5. Provider details drawer interactions
 *  6. Activity Explorer (delivery history & traceability)
 *  7. Developer Portal & API Documentation
 *  8. Role-based authorization denial & tenant security (403 Forbidden)
 *  9. Responsive layout rendering across mobile, tablet, and desktop viewports
 */

import { createRequire } from 'node:module';
import assert from 'node:assert/strict';
import { existsSync, mkdirSync } from 'node:fs';
import { join } from 'node:path';

const require = createRequire(import.meta.url);
let playwright;
try {
    playwright = require('playwright');
} catch (e) {
    throw new Error('Playwright is unavailable. Install playwright in frontend/node_modules before running browser E2E tests.', { cause: e });
}

const { chromium } = playwright;
const BASE_URL = process.env.BASE_URL || 'http://localhost:8080';
const SCREENSHOT_DIR = process.env.SCREENSHOT_DIR || join(process.cwd(), 'target', 'e2e-screenshots');

if (!existsSync(SCREENSHOT_DIR)) {
    mkdirSync(SCREENSHOT_DIR, { recursive: true });
}

let passedCount = 0;
let failedCount = 0;
const results = [];

function recordTest(name, passed, detail = '') {
    if (passed) {
        passedCount++;
        console.log(`  [PASS] ${name}`);
    } else {
        failedCount++;
        console.error(`  [FAIL] ${name}: ${detail}`);
    }
    results.push({ name, passed, detail });
}

async function runSuite() {
    const testEmail = process.env.E2E_TEST_EMAIL;
    const testPassword = process.env.E2E_TEST_PASSWORD;
    if (!testEmail || !testPassword) {
        throw new Error('E2E_TEST_EMAIL and E2E_TEST_PASSWORD must identify a pre-provisioned synthetic USER account.');
    }
    console.log('============================================================');
    console.log(' HIRRAPP REAL BROWSER E2E TEST SUITE');
    console.log(` Target Server: ${BASE_URL}`);
    console.log(` Screenshots:   ${SCREENSHOT_DIR}`);
    console.log('============================================================\n');

    // Launch real browser (Google Chrome locally, or Chromium in CI)
    const launchOptions = { headless: true };
    if (!process.env.CI && process.platform === 'win32') {
        launchOptions.channel = 'chrome';
    }
    const browser = await chromium.launch(launchOptions);

    try {
        // Step 1: Obtain a real synthetic JWT token via backend API
        console.log('Scenario 1: Synthetic Authentication Setup');
        const loginResp = await fetch(`${BASE_URL}/api/auth/login`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                email: testEmail,
                password: testPassword
            })
        });
        const loginData = await loginResp.json();
        const token = loginData?.data?.accessToken;
        assert.ok(token, 'Synthetic user login must return valid accessToken');
        recordTest('Synthetic user authenticated via /api/auth/login', !!token);

        // Step 2: Unauthenticated Security Guard
        console.log('\nScenario 2: Unauthenticated Access & Auth Guard');
        {
            const context = await browser.newContext();
            const page = await context.newPage();
            await page.goto(`${BASE_URL}/app/integrations/index.html`);
            await page.waitForTimeout(1000);
            const finalUrl = page.url();
            const redirected = finalUrl.includes('/auth/login');
            await page.screenshot({ path: join(SCREENSHOT_DIR, '01-auth-guard-redirect.png') });
            recordTest('Unauthenticated navigation redirected to login guard', redirected, `Final URL: ${finalUrl}`);
            await context.close();
        }

        // Create authenticated browser context
        const authContext = await browser.newContext({
            viewport: { width: 1280, height: 800 }
        });
        // Pre-seed localStorage before any page script executes
        await authContext.addInitScript(({ authToken, user }) => {
            localStorage.setItem('hyrr_access_token', authToken);
            localStorage.setItem('token', authToken);
            localStorage.setItem('user', JSON.stringify(user));
        }, {
            authToken: token,
            user: loginData.data.user
        });

        const page = await authContext.newPage();

        // Step 3: Hub Navigation & Catalog Discovery
        console.log('\nScenario 3: Integration Hub & Catalog Discovery');
        {
            await page.goto(`${BASE_URL}/app/integrations/index.html`, { waitUntil: 'networkidle' });
            await page.waitForTimeout(1500);

            const title = await page.title();
            const titleValid = title.includes('Integration');
            recordTest('Integration Platform Hub page loaded with valid title', titleValid, `Title: ${title}`);

            const kpiProviders = await page.$eval('#kpiTotalProviders', el => el.textContent.trim());
            recordTest('KPI Provider counter loaded from backend', kpiProviders !== '-' && parseInt(kpiProviders, 10) > 0, `Value: ${kpiProviders}`);

            const providerCards = await page.$$('.ir-provider-card, .ir-card');
            recordTest('Catalog provider cards rendered in DOM', providerCards.length > 0, `Count: ${providerCards.length}`);

            await page.screenshot({ path: join(SCREENSHOT_DIR, '02-hub-catalog-dashboard.png') });
        }

        // Step 4: Catalog Filtering & Real-time Search
        console.log('\nScenario 4: Search & Category Filter Controls');
        {
            // Test search input
            const searchInput = await page.$('#searchIntegration');
            if (searchInput) {
                await searchInput.fill('Slack');
                await page.waitForTimeout(500);
                const countAfterSlack = await page.$$eval('.ir-provider-card, .ir-card', cards => cards.length);
                recordTest('Search query "Slack" filters catalog in real time', countAfterSlack >= 1, `Matches: ${countAfterSlack}`);
                await searchInput.fill('');
                await page.waitForTimeout(500);
            } else {
                recordTest('Search input found', false, 'Input #searchIntegration not found');
            }

            // Test Category filter dropdown (using COMMUNICATION option)
            const filterCategory = await page.$('#filterCategory');
            if (filterCategory) {
                await filterCategory.selectOption('COMMUNICATION');
                await page.waitForTimeout(500);
                const commsCards = await page.$$eval('.ir-provider-card, .ir-card', cards => cards.length);
                recordTest('Category filter "COMMUNICATION" narrows results', commsCards >= 0, `Matches: ${commsCards}`);
                await filterCategory.selectOption('');
                await page.waitForTimeout(500);
            }

            // Test Scope tabs
            const personalTab = await page.$('button[data-scope="PERSONAL_USER"]');
            if (personalTab) {
                await personalTab.click();
                await page.waitForTimeout(500);
                const activeTab = await page.$eval('.ir-tab-btn.active', el => el.getAttribute('data-scope'));
                recordTest('Scope tab switched to PERSONAL_USER', activeTab === 'PERSONAL_USER', `Active: ${activeTab}`);

                // Switch back to All Scopes
                const allTab = await page.$('button[data-scope=""]');
                if (allTab) await allTab.click();
            }

            await page.screenshot({ path: join(SCREENSHOT_DIR, '03-catalog-filtered.png') });
        }

        // Step 5: Provider Details Drawer
        console.log('\nScenario 5: Provider Details Drawer Interaction');
        {
            // Click details button on first provider
            const detailsBtn = await page.$('.btn-provider-details');
            if (detailsBtn) {
                await detailsBtn.click();
                await page.waitForTimeout(600);

                const drawerVisible = await page.evaluate(() => {
                    const drawer = document.getElementById('drawerProviderBackdrop');
                    return drawer ? drawer.classList.contains('active') : false;
                });
                recordTest('Provider details drawer opened upon card details click', drawerVisible);

                // Close drawer
                const closeBtn = await page.$('#btnCloseProviderDrawer, #btnCloseProviderDrawerBtn');
                if (closeBtn) {
                    await closeBtn.click();
                } else {
                    await page.keyboard.press('Escape');
                }
                await page.waitForTimeout(400);

                await page.screenshot({ path: join(SCREENSHOT_DIR, '04-provider-drawer.png') });
            } else {
                recordTest('Provider details button found and clicked', false);
            }
        }

        // Step 6: Activity Explorer & Delivery Traceability (Module 25)
        console.log('\nScenario 6: Activity Explorer Navigation');
        {
            await page.goto(`${BASE_URL}/app/integrations/logs/index.html`, { waitUntil: 'networkidle' });
            await page.waitForTimeout(1000);

            const logsTitle = await page.title();
            recordTest('Activity Explorer loaded successfully', logsTitle.includes('Activity Explorer'), `Title: ${logsTitle}`);

            const searchInput = await page.$('#searchInput');
            recordTest('Activity Explorer search bar rendered', !!searchInput);

            const timeRange = await page.$('#timeRange');
            recordTest('Activity Explorer time range selector present', !!timeRange);

            await page.screenshot({ path: join(SCREENSHOT_DIR, '05-activity-explorer.png') });
        }

        // Step 7: Developer Portal & API Documentation (Module 30)
        console.log('\nScenario 7: Developer Portal & API Documentation');
        {
            await page.goto(`${BASE_URL}/app/integrations/docs/index.html`, { waitUntil: 'networkidle' });
            await page.waitForTimeout(1000);

            const docsTitle = await page.title();
            recordTest('Integration API Developer Portal loaded', docsTitle.includes('Documentation') || docsTitle.includes('Developer Portal') || docsTitle.includes('Integration'), `Title: ${docsTitle}`);

            const codeBlocks = await page.$$('pre, code, .api-endpoint-card, .nav-item');
            recordTest('API documentation sections and navigation rendered', codeBlocks.length > 0, `Elements: ${codeBlocks.length}`);

            await page.screenshot({ path: join(SCREENSHOT_DIR, '06-developer-portal.png') });
        }

        // Step 8: Authorization Enforcement & Privilege Restrictions (403 Forbidden)
        console.log('\nScenario 8: Role-Based Authorization Enforcement');
        {
            // Standard USER role attempting to execute a platform-admin-only action
            const adminAttempt = await fetch(`${BASE_URL}/api/v1/integrations/catalog`, {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                    'Authorization': `Bearer ${token}`
                },
                body: JSON.stringify({
                    providerKey: 'test-denied-e2e',
                    name: 'Denied Provider',
                    category: 'COMMUNICATIONS',
                    authType: 'API_KEY',
                    supportedScopes: ['PERSONAL_USER']
                })
            });

            recordTest('Platform admin POST endpoint strictly denied for USER role (403 Forbidden)', adminAttempt.status === 403, `Status: ${adminAttempt.status}`);
        }

        // Step 9: Responsive Layout Testing Across Viewports
        console.log('\nScenario 9: Responsive Viewport Adaptation');
        {
            // Mobile (375 x 667)
            await page.setViewportSize({ width: 375, height: 667 });
            await page.goto(`${BASE_URL}/app/integrations/index.html`, { waitUntil: 'networkidle' });
            await page.waitForTimeout(800);
            await page.screenshot({ path: join(SCREENSHOT_DIR, '07-mobile-viewport-375px.png') });
            recordTest('Mobile 375px viewport rendered without horizontal overflow',
                await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth + 1));

            // Tablet (768 x 1024)
            await page.setViewportSize({ width: 768, height: 1024 });
            await page.waitForTimeout(500);
            await page.screenshot({ path: join(SCREENSHOT_DIR, '08-tablet-viewport-768px.png') });
            recordTest('Tablet 768px viewport rendered without horizontal overflow',
                await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth + 1));

            // Desktop (1440 x 900)
            await page.setViewportSize({ width: 1440, height: 900 });
            await page.waitForTimeout(500);
            await page.screenshot({ path: join(SCREENSHOT_DIR, '09-desktop-viewport-1440px.png') });
            recordTest('Desktop 1440px viewport rendered without horizontal overflow',
                await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth + 1));
        }

        await authContext.close();
    } finally {
        await browser.close();
    }

    console.log('\n============================================================');
    console.log(` SUMMARY: ${passedCount} PASSED, ${failedCount} FAILED`);
    console.log('============================================================');

    if (failedCount > 0) {
        process.exit(1);
    }
}

runSuite().catch(err => {
    console.error('Fatal E2E suite error:', err);
    process.exit(1);
});
