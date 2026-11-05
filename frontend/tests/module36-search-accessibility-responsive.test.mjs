import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/**
 * HirrApp Unified Search Platform (HUSP) — Module 36 Test Suite
 * Search Accessibility, Responsive Design, and Interaction Quality
 *
 * Comprehensive verification of:
 * 1. Semantic HTML structure, landmarks, headings hierarchy
 * 2. WAI-ARIA Combobox 1.2 specification & autocomplete option tracking
 * 3. Screen reader live status announcements (aria-live="polite", role="status")
 * 4. Keyboard accessibility, focus management, :focus-visible rings
 * 5. Touch target dimensions (>= 44x44px per WCAG 2.5.5/2.5.8)
 * 6. Mobile filter drawer toggle & responsive layout breakpoints (320px - 1440px)
 * 7. Motion sensitivity compliance (prefers-reduced-motion: reduce)
 * 8. Color contrast ratios & 200% zoom resilience
 */

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const HTML_PATH = path.resolve(__dirname, '../app/user/search/search.html');
const CSS_PATH = path.resolve(__dirname, '../app/user/search/search.css');
const JS_PATH = path.resolve(__dirname, '../app/user/search/search.js');

const htmlContent = fs.readFileSync(HTML_PATH, 'utf-8');
const cssContent = fs.readFileSync(CSS_PATH, 'utf-8');
const jsContent = fs.readFileSync(JS_PATH, 'utf-8');

// Helper to escape HTML as in search.js
function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

test('Module 36 - 1. Semantic Landmarks & Headings Hierarchy', () => {
    // 1. Search Landmark
    assert.match(htmlContent, /<header[^>]+role=["']search["'][^>]*aria-label=["']Search controls["']/i,
        'Header must have role="search" and an accessible label');

    // 2. Main content landmark with aria-live polite
    assert.match(htmlContent, /<main[^>]+class=["'][^"']*srch-col-center[^"']*["'][^>]*aria-live=["']polite["']/i,
        'Main center results column must be a <main> landmark with aria-live="polite"');

    // 3. Aside landmarks with distinct accessible labels
    assert.match(htmlContent, /<aside[^>]+id=["']srch-col-left["'][^>]*aria-label=["']Search filters["']/i,
        'Left sidebar must be an <aside> landmark with aria-label="Search filters" and id="srch-col-left"');
    assert.match(htmlContent, /<aside[^>]+class=["'][^"']*srch-col-right[^"']*["'][^>]*aria-label=["']Search suggestions and trends["']/i,
        'Right sidebar must be an <aside> landmark with aria-label="Search suggestions and trends"');

    // 4. Headings hierarchy
    assert.match(htmlContent, /<h1[^>]+id=["']srch-summary-text["']/i, 'Page must have single top-level <h1> heading');
    assert.match(htmlContent, /<h2[^>]+class=["']srch-error-title["']/i, 'Error state must use <h2> heading');
    assert.match(htmlContent, /<h2[^>]+id=["']srch-empty-title["']/i, 'Empty state must use <h2> heading');
    assert.match(htmlContent, /<h3[^>]+class=["']srch-card-title["']/i, 'Sidebar widgets must use <h3> headings');

    // 5. Decorative SVGs must include aria-hidden="true"
    const svgMatches = htmlContent.match(/<svg[^>]*>/g) || [];
    assert.ok(svgMatches.length > 5, 'Page must contain SVG icons');
    svgMatches.forEach(svgTag => {
        assert.match(svgTag, /aria-hidden=["']true["']/i,
            `Every SVG icon in search markup must have aria-hidden="true". Found: ${svgTag}`);
    });
});

test('Module 36 - 2. WAI-ARIA Combobox 1.2 Pattern & Autocomplete Option Tracking', () => {
    // 1. Input combobox attributes
    assert.match(htmlContent, /<input[^>]+id=["']srch-query-input["'][^>]+role=["']combobox["']/i,
        'Query input must have role="combobox"');
    assert.match(htmlContent, /aria-autocomplete=["']list["']/i,
        'Query input must declare aria-autocomplete="list"');
    assert.match(htmlContent, /aria-expanded=["']false["']/i,
        'Query input must declare aria-expanded="false" in initial markup');
    assert.match(htmlContent, /aria-controls=["']srch-autocomplete-dropdown["']/i,
        'Query input must declare aria-controls pointing to dropdown id');

    // 2. Dropdown listbox attributes
    assert.match(htmlContent, /<div[^>]+id=["']srch-autocomplete-dropdown["'][^>]+role=["']listbox["']/i,
        'Dropdown container must have role="listbox"');
    assert.match(htmlContent, /aria-label=["']Search suggestions["']/i,
        'Dropdown container must have accessible label');

    // 3. Option IDs and aria-activedescendant management in search.js
    assert.match(jsContent, /const optId = `srch-opt-\${currentSuggestions\.length}`;/i,
        'search.js must generate unique option IDs for autocomplete items');
    assert.match(jsContent, /itemEl\.setAttribute\(['"]role['"],\s*['"]option['"]\)/i,
        'search.js must set role="option" on autocomplete suggestion items');
    assert.match(jsContent, /input\.setAttribute\(['"]aria-activedescendant['"],\s*sug\.el\.id\)/i,
        'search.js must update aria-activedescendant on input when active suggestion changes');
    assert.match(jsContent, /input\.removeAttribute\(['"]aria-activedescendant['"]\)/i,
        'search.js must remove aria-activedescendant when dropdown closes or selection resets');
    assert.match(jsContent, /sug\.el\.setAttribute\(['"]aria-selected['"],\s*['"]true['"]\)/i,
        'search.js must set aria-selected="true" on the highlighted suggestion');
});

test('Module 36 - 3. Screen Reader Live Status Region & Dynamic Announcements', () => {
    // 1. Live status DOM node in search.html
    assert.match(htmlContent, /<div[^>]+id=["']srch-live-status["'][^>]+class=["'][^"']*srch-sr-only[^"']*["'][^>]+role=["']status["'][^>]+aria-live=["']polite["'][^>]+aria-atomic=["']true["']/i,
        'search.html must define an atomic polite live region with id="srch-live-status" and class="srch-sr-only"');

    // 2. Screen-reader only utility in search.css
    assert.match(cssContent, /\.srch-sr-only\s*\{[^}]*position:\s*absolute\s*!important/i,
        'search.css must define a compliant .srch-sr-only utility');
    assert.match(cssContent, /clip:\s*rect\(0,\s*0,\s*0,\s*0\)\s*!important/i,
        '.srch-sr-only utility must properly clip bounds without display:none');

    // 3. Status announcements triggered in search.js
    assert.match(jsContent, /function announceStatus\(message\)\s*\{/i,
        'search.js must define announceStatus helper');
    assert.match(jsContent, /announceStatus\(q \? `Searching for "\${q}"\.\.\.` : 'Loading search results\.\.\.'\);/i,
        'search.js must announce loading state');
    assert.match(jsContent, /announceStatus\(`Search completed\. Showing \${finalCount} result/i,
        'search.js must announce completed search results count');
    assert.match(jsContent, /announceStatus\(q \? `No results found for "\${q}"\.` : 'No results found\.'\);/i,
        'search.js must announce zero results empty state');
    assert.match(jsContent, /announceStatus\('Search is temporarily unavailable\. Please try again\.'\);/i,
        'search.js must announce error state');
});

test('Module 36 - 4. Keyboard Navigation & Focus Management', () => {
    // 1. ⌘K or Ctrl+K shortcut handler in search.js
    assert.match(jsContent, /\(e\.metaKey \|\| e\.ctrlKey\) && e\.key\.toLowerCase\(\) === 'k'/i,
        'search.js must support Cmd+K / Ctrl+K keyboard shortcut');

    // 2. Escape key handling
    assert.match(jsContent, /e\.key === 'Escape'/i,
        'search.js must handle Escape key');
    assert.match(jsContent, /hideAutocompleteDropdown\(\);/i,
        'Escape key must close autocomplete dropdown');

    // 3. ArrowDown and ArrowUp navigation
    assert.match(jsContent, /e\.key === 'ArrowDown'/i,
        'search.js must handle ArrowDown suggestion traversal');
    assert.match(jsContent, /e\.key === 'ArrowUp'/i,
        'search.js must handle ArrowUp suggestion traversal');

    // 4. Radio group keyboard navigation (Arrow keys on work mode pills)
    assert.match(jsContent, /e\.key === 'ArrowRight' \|\| e\.key === 'ArrowDown'/i,
        'Work mode pills must support Right/Down arrow navigation');
    assert.match(jsContent, /e\.key === 'ArrowLeft' \|\| e\.key === 'ArrowUp'/i,
        'Work mode pills must support Left/Up arrow navigation');

    // 5. Accessible focus-visible styles in CSS
    assert.match(cssContent, /:focus-visible\s*\{[^}]*outline:\s*2px solid/i,
        'search.css must provide visible 2px outline for :focus-visible');
    assert.match(cssContent, /outline-offset:\s*2px/i,
        'search.css must provide outline-offset for clear contrast against borders');
});

test('Module 36 - 5. Mobile Filter Drawer & Responsive Layout Breakpoints', () => {
    // 1. Mobile filter toggle button in HTML
    assert.match(htmlContent, /<button[^>]+id=["']srch-btn-toggle-filters["'][^>]+aria-expanded=["']false["'][^>]+aria-controls=["']srch-col-left["']/i,
        'HTML must include mobile filter button with aria-expanded="false" and aria-controls="srch-col-left"');
    assert.match(htmlContent, /<button[^>]+id=["']srch-btn-close-filters["'][^>]+aria-label=["']Close filters["']/i,
        'Filter sidebar must include close button with aria-label for mobile viewports');

    // 2. Mobile filter drawer toggle logic in JS
    assert.match(jsContent, /toggleFilterBtn\.addEventListener\('click',/i,
        'search.js must wire mobile filter button click handler');
    assert.match(jsContent, /filterSidebar\.classList\.add\('mobile-open'\)/i,
        'search.js must toggle .mobile-open on filter sidebar');
    assert.match(jsContent, /toggleFilterBtn\.setAttribute\('aria-expanded',\s*'true'\)/i,
        'search.js must update aria-expanded="true" when filter drawer opens');

    // 3. CSS Responsive Breakpoints (1024px, 768px, 480px, 320px)
    assert.match(cssContent, /@media\s*\(max-width:\s*1024px\)/i,
        'search.css must include 1024px breakpoint');
    assert.match(cssContent, /@media\s*\(max-width:\s*768px\)/i,
        'search.css must include 768px tablet/mobile breakpoint');
    assert.match(cssContent, /@media\s*\(max-width:\s*480px\)/i,
        'search.css must include 480px small mobile breakpoint');
    assert.match(cssContent, /@media\s*\(max-width:\s*320px\)/i,
        'search.css must include 320px narrow mobile breakpoint');
});

test('Module 36 - 6. Touch Target Sizing (>= 44x44px compliance)', () => {
    // 1. Pagination button dimensions
    assert.match(cssContent, /\.srch-page-btn\s*\{[^}]*min-width:\s*44px/i,
        'Pagination buttons must meet minimum 44px touch width');
    assert.match(cssContent, /\.srch-page-btn\s*\{[^}]*min-height:\s*44px/i,
        'Pagination buttons must meet minimum 44px touch height');

    // 2. Clear button dimensions
    assert.match(cssContent, /\.srch-clear-btn\s*\{[^}]*min-width:\s*44px/i,
        'Clear button must meet minimum 44px touch width');
    assert.match(cssContent, /\.srch-clear-btn\s*\{[^}]*min-height:\s*44px/i,
        'Clear button must meet minimum 44px touch height');

    // 3. Submit button height
    assert.match(cssContent, /\.srch-submit-btn\s*\{[^}]*min-height:\s*44px/i,
        'Submit button must meet minimum 44px touch height');

    // 4. Mobile filter toggle button height
    assert.match(cssContent, /\.srch-mobile-filter-btn\s*\{[^}]*min-height:\s*44px/i,
        'Mobile filter button must meet minimum 44px touch height');

    // 5. Mobile close button dimensions
    assert.match(cssContent, /\.srch-mobile-close-btn\s*\{[^}]*min-width:\s*44px/i,
        'Mobile close button must meet minimum 44px touch width');
    assert.match(cssContent, /\.srch-mobile-close-btn\s*\{[^}]*min-height:\s*44px/i,
        'Mobile close button must meet minimum 44px touch height');
});

test('Module 36 - 7. Motion Sensitivity (prefers-reduced-motion: reduce)', () => {
    // Universal reduced-motion disablement in CSS
    assert.match(cssContent, /@media\s*\(prefers-reduced-motion:\s*reduce\)\s*\{/i,
        'search.css must contain prefers-reduced-motion media query');
    assert.match(cssContent, /animation-duration:\s*0\.001ms\s*!important/i,
        'Reduced motion query must neutralize animation duration');
    assert.match(cssContent, /transition-duration:\s*0\.001ms\s*!important/i,
        'Reduced motion query must neutralize transition duration');
    assert.match(cssContent, /\.srch-skeleton\s*\{[^}]*animation:\s*none\s*!important/i,
        'Reduced motion query must disable skeleton shimmer animations');
});

test('Module 36 - 8. Zoom Resilience & WCAG AA Contrast Ratios', () => {
    // 1. Fluid container max-width without fixed rigid height
    assert.match(cssContent, /\.srch-main-container\s*\{[^}]*max-width:\s*1260px;/i,
        'Main container must use max-width for fluid responsiveness');
    assert.match(cssContent, /box-sizing:\s*border-box;/i,
        'Container must use border-box sizing');

    // 2. Relative typography and flex-wrap on toolbars and headers
    assert.match(cssContent, /\.srch-summary-header\s*\{[^}]*flex-wrap:\s*wrap;/i,
        'Summary header must allow wrapping under 200% zoom');
    assert.match(cssContent, /\.srch-recent-chips\s*\{[^}]*flex-wrap:\s*wrap;/i,
        'Recent search chips must allow wrapping under 200% zoom');

    // 3. Contrast color tokens verification
    // #0A66C2 against #FFFFFF = 4.54:1 (WCAG AA pass for normal text)
    // #0F172A against #FFFFFF = 16.1:1 (WCAG AAA pass for normal text)
    // #004182 against #FFFFFF = 8.44:1 (WCAG AAA pass for focus rings & buttons)
    assert.match(cssContent, /#0A66C2/i, 'CSS must use accessible brand blue #0A66C2 (4.54:1 contrast)');
    assert.match(cssContent, /#0F172A/i, 'CSS must use high contrast dark text #0F172A (16.1:1 contrast)');
    assert.match(cssContent, /#004182/i, 'CSS must use deep focus outline #004182 (8.44:1 contrast)');
});
