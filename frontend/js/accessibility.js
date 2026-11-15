/**
 * =============================================================================
 * Module 131 — Enterprise Accessibility Compliance & Inclusive Design System
 * JavaScript Core Accessibility Engine (WCAG 2.2 Level AA)
 * =============================================================================
 */

(function (global) {
  'use strict';

  let activeTrapHandler = null;
  let previousFocusedElement = null;
  let liveRegionPolite = null;
  let liveRegionAssertive = null;

  const FOCUSABLE_SELECTOR = [
    'a[href]:not([tabindex="-1"])',
    'area[href]:not([tabindex="-1"])',
    'input:not([disabled]):not([tabindex="-1"])',
    'select:not([disabled]):not([tabindex="-1"])',
    'textarea:not([disabled]):not([tabindex="-1"])',
    'button:not([disabled]):not([tabindex="-1"])',
    'iframe:not([tabindex="-1"])',
    '[tabindex]:not([tabindex="-1"])',
    '[contentEditable=true]:not([tabindex="-1"])'
  ].join(', ');

  /**
   * Initializes live regions for screen readers
   */
  function initLiveRegions() {
    if (typeof document === 'undefined') return;

    if (!liveRegionPolite) {
      liveRegionPolite = document.createElement('div');
      liveRegionPolite.id = 'a11y-live-polite';
      liveRegionPolite.className = 'a11y-live-region';
      liveRegionPolite.setAttribute('role', 'status');
      liveRegionPolite.setAttribute('aria-live', 'polite');
      liveRegionPolite.setAttribute('aria-atomic', 'true');
      document.body.appendChild(liveRegionPolite);
    }

    if (!liveRegionAssertive) {
      liveRegionAssertive = document.createElement('div');
      liveRegionAssertive.id = 'a11y-live-assertive';
      liveRegionAssertive.className = 'a11y-live-region';
      liveRegionAssertive.setAttribute('role', 'alert');
      liveRegionAssertive.setAttribute('aria-live', 'assertive');
      liveRegionAssertive.setAttribute('aria-atomic', 'true');
      document.body.appendChild(liveRegionAssertive);
    }
  }

  /**
   * Announces a message to screen readers via live regions (WCAG 4.1.3)
   * @param {string} message 
   * @param {'polite' | 'assertive'} priority 
   */
  function announceStatus(message, priority = 'polite') {
    initLiveRegions();
    const target = priority === 'assertive' ? liveRegionAssertive : liveRegionPolite;
    if (target) {
      // Clear before updating to force assistive tech announcement
      target.textContent = '';
      setTimeout(() => {
        target.textContent = message;
      }, 50);
    }
  }

  /**
   * Traps keyboard focus within the specified container (WCAG 2.1.2)
   * @param {HTMLElement} container 
   * @param {Function} onEscape 
   */
  function trapFocus(container, onEscape = null) {
    if (!container) return;

    // Remember trigger element to restore later
    if (document.activeElement) {
      previousFocusedElement = document.activeElement;
    }

    releaseFocus(); // clear any previous handler

    const focusables = Array.from(container.querySelectorAll(FOCUSABLE_SELECTOR))
      .filter(el => el.offsetWidth > 0 || el.offsetHeight > 0 || el.getClientRects().length > 0);

    if (focusables.length > 0) {
      focusables[0].focus();
    } else {
      container.setAttribute('tabindex', '-1');
      container.focus();
    }

    activeTrapHandler = function (e) {
      if (e.key === 'Escape' || e.keyCode === 27) {
        if (typeof onEscape === 'function') {
          e.preventDefault();
          onEscape();
        }
        return;
      }

      if (e.key !== 'Tab' && e.keyCode !== 9) return;

      const currentFocusables = Array.from(container.querySelectorAll(FOCUSABLE_SELECTOR))
        .filter(el => el.offsetWidth > 0 || el.offsetHeight > 0 || el.getClientRects().length > 0);

      if (currentFocusables.length === 0) {
        e.preventDefault();
        return;
      }

      const firstEl = currentFocusables[0];
      const lastEl = currentFocusables[currentFocusables.length - 1];

      if (e.shiftKey) {
        if (document.activeElement === firstEl || document.activeElement === container) {
          e.preventDefault();
          lastEl.focus();
        }
      } else {
        if (document.activeElement === lastEl) {
          e.preventDefault();
          firstEl.focus();
        }
      }
    };

    container.addEventListener('keydown', activeTrapHandler);
  }

  /**
   * Releases focus trap and restores focus to original trigger element (WCAG 2.4.3)
   */
  function releaseFocus() {
    if (activeTrapHandler) {
      document.removeEventListener('keydown', activeTrapHandler);
      activeTrapHandler = null;
    }
    if (previousFocusedElement && typeof previousFocusedElement.focus === 'function') {
      try {
        previousFocusedElement.focus();
      } catch (err) {
        // ignore if element is no longer attached
      }
      previousFocusedElement = null;
    }
  }

  /**
   * Applies user accessibility preferences to DOM root
   * @param {Object} prefs 
   */
  function applyPreferences(prefs = {}) {
    if (typeof document === 'undefined') return;
    const root = document.documentElement;

    if (prefs.contrastMode && prefs.contrastMode !== 'STANDARD') {
      root.setAttribute('data-a11y-contrast', prefs.contrastMode.toLowerCase().replace('_', '-'));
    } else {
      root.removeAttribute('data-a11y-contrast');
    }

    if (prefs.textScalePercent && prefs.textScalePercent > 100) {
      root.setAttribute('data-a11y-text-scale', String(prefs.textScalePercent));
    } else {
      root.removeAttribute('data-a11y-text-scale');
    }

    if (prefs.reducedMotionOverride && prefs.reducedMotionOverride === 'ENABLED') {
      root.setAttribute('data-a11y-motion', 'reduced');
    } else {
      root.removeAttribute('data-a11y-motion');
    }

    if (prefs.fontPreference && prefs.fontPreference !== 'DEFAULT') {
      root.setAttribute('data-a11y-font', prefs.fontPreference.toLowerCase().replace('_', '-'));
    } else {
      root.removeAttribute('data-a11y-font');
    }
  }

  /**
   * Runs client-side automated accessibility audit against root node
   * @param {HTMLElement} root 
   * @returns {Object} audit results
   */
  function runDOMAccessibilityAudit(root = document.body) {
    if (!root) return { score: 100, passed: 0, failed: 0, issues: [] };

    const issues = [];
    let passed = 0;

    // 1. Check Single H1
    const h1s = root.querySelectorAll('h1');
    if (h1s.length === 0) {
      issues.push({
        ruleId: 'RULE-1.3.1-LANDMARKS',
        wcagCriterion: '1.3.1',
        severity: 'MAJOR',
        component: 'HeadingHierarchy',
        message: 'No primary <h1> found in document'
      });
    } else if (h1s.length > 1) {
      issues.push({
        ruleId: 'RULE-1.3.1-LANDMARKS',
        wcagCriterion: '1.3.1',
        severity: 'MAJOR',
        component: 'HeadingHierarchy',
        message: `Multiple (${h1s.length}) <h1> elements found in single view`
      });
    } else {
      passed++;
    }

    // 2. Check Image Alt Attributes
    const images = root.querySelectorAll('img');
    let imgAltFailures = 0;
    images.forEach((img, idx) => {
      if (!img.hasAttribute('alt')) {
        imgAltFailures++;
        issues.push({
          ruleId: 'RULE-1.1.1-IMG-ALT',
          wcagCriterion: '1.1.1',
          severity: 'CRITICAL',
          component: 'ImageAlt',
          selector: `img[index="${idx}"]`,
          message: 'Image is missing alt attribute'
        });
      }
    });
    if (imgAltFailures === 0) passed++;

    // 3. Check Form Inputs Have Labels
    const inputs = root.querySelectorAll('input:not([type="hidden"]), select, textarea');
    let inputLabelFailures = 0;
    inputs.forEach((input) => {
      const id = input.getAttribute('id');
      const hasLabel = id && root.querySelector(`label[for="${id}"]`);
      const hasAriaLabel = input.hasAttribute('aria-label') || input.hasAttribute('aria-labelledby');
      if (!hasLabel && !hasAriaLabel) {
        inputLabelFailures++;
        issues.push({
          ruleId: 'RULE-3.3.2-LABELS',
          wcagCriterion: '3.3.2',
          severity: 'CRITICAL',
          component: 'FormInput',
          selector: id ? `#${id}` : input.tagName.toLowerCase(),
          message: `Input [${input.name || id || 'unnamed'}] has no programmatic label`
        });
      }
    });
    if (inputLabelFailures === 0) passed++;

    // 4. Check Buttons Have Accessible Names
    const buttons = root.querySelectorAll('button, [role="button"]');
    let btnNameFailures = 0;
    buttons.forEach((btn) => {
      const text = btn.textContent ? btn.textContent.trim() : '';
      const ariaLabel = btn.getAttribute('aria-label');
      const ariaLabelledby = btn.getAttribute('aria-labelledby');
      const title = btn.getAttribute('title');
      if (!text && !ariaLabel && !ariaLabelledby && !title) {
        btnNameFailures++;
        issues.push({
          ruleId: 'RULE-4.1.2-NAME-ROLE-VAL',
          wcagCriterion: '4.1.2',
          severity: 'CRITICAL',
          component: 'ButtonName',
          selector: btn.className ? `.${btn.className.split(' ')[0]}` : 'button',
          message: 'Interactive button has no text content or accessible name'
        });
      }
    });
    if (btnNameFailures === 0) passed++;

    // 5. Check Landmark Structure
    const hasMain = root.querySelector('main, [role="main"]') !== null;
    if (hasMain) {
      passed++;
    } else {
      issues.push({
        ruleId: 'RULE-1.3.1-LANDMARKS',
        wcagCriterion: '1.3.1',
        severity: 'MAJOR',
        component: 'Landmarks',
        message: 'No <main> landmark region found on page'
      });
    }

    const totalEvaluated = 5;
    const failed = issues.length;
    const score = Math.max(0, Math.round(((totalEvaluated - failed) / totalEvaluated) * 100));

    return {
      score: score,
      totalEvaluated: totalEvaluated,
      passed: passed,
      failed: failed,
      issues: issues
    };
  }

  // Export engine
  const A11yEngine = {
    initLiveRegions,
    announceStatus,
    trapFocus,
    releaseFocus,
    applyPreferences,
    runDOMAccessibilityAudit,
    FOCUSABLE_SELECTOR
  };

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = A11yEngine;
  } else {
    global.A11yEngine = A11yEngine;
  }

})(typeof window !== 'undefined' ? window : this);

