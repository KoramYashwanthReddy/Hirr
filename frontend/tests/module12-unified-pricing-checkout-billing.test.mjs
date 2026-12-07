import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, existsSync } from 'node:fs';
import { join } from 'node:path';

/**
 * Module 12: Unified Pricing, Checkout & Billing Frontend Test Suite
 */
test('HirrApp Module 12 — Unified Pricing, Checkout & Billing Frontend', async (t) => {
  const frontendDir = existsSync(join(process.cwd(), 'frontend'))
    ? join(process.cwd(), 'frontend')
    : process.cwd();

  await t.test('1. Pricing Consistency & Canonical Plan Code Preservation', () => {
    // A. Landing Pricing Page
    const pricingTsxPath = existsSync(join(frontendDir, 'src', 'features', 'landing', 'pages', 'PricingPage.tsx'))
      ? join(frontendDir, 'src', 'features', 'landing', 'pages', 'PricingPage.tsx')
      : join(frontendDir, 'src', 'landing', 'pages', 'PricingPage.tsx');
    assert.equal(existsSync(pricingTsxPath), true, 'PricingPage.tsx must exist');
    const pricingTsx = readFileSync(pricingTsxPath, 'utf-8');

    // Must preserve canonical plan codes: FREE, PREMIUM, PRO
    assert.match(pricingTsx, /id:\s*'FREE'/, 'PricingPage must preserve FREE plan code');
    assert.match(pricingTsx, /id:\s*'PREMIUM'/, 'PricingPage must preserve PREMIUM plan code');
    assert.match(pricingTsx, /id:\s*'PRO'/, 'PricingPage must preserve PRO plan code');

    // Must query canonical plans endpoint
    assert.match(pricingTsx, /\/api\/v1\/plans/, 'PricingPage must query canonical /api/v1/plans endpoint');

    // Must format in INR (₹)
    assert.match(pricingTsx, /₹/, 'PricingPage must display amounts in INR currency');
    assert.doesNotMatch(pricingTsx, /\$199|\$79/, 'PricingPage must not hardcode obsolete USD prices');

    // B. Organization Subscription & Billing Page
    const subBillingHtmlPath = join(frontendDir, 'app', 'company-owner', 'business', 'subscription-billing', 'subscription-billing.html');
    assert.equal(existsSync(subBillingHtmlPath), true, 'subscription-billing.html must exist');
    const subBillingHtml = readFileSync(subBillingHtmlPath, 'utf-8');

    // Must not contain fake plans or hardcoded USD values in initial template
    assert.doesNotMatch(subBillingHtml, /\$199|\$79/, 'subscription-billing.html must not hardcode USD prices ($199 or $79)');
    assert.doesNotMatch(subBillingHtml, />Growth<\/h3>/, 'subscription-billing.html must not contain hardcoded fake Growth tier');
    assert.doesNotMatch(subBillingHtml, />Scale Enterprise<\/h3>/, 'subscription-billing.html must not contain hardcoded fake Scale Enterprise tier');
    assert.match(subBillingHtml, /id="co-plans-grid"/, 'subscription-billing.html must contain dynamic plans grid container');

    // C. Upgrade & Checkout Page
    const upgradeHtmlPath = join(frontendDir, 'app', 'user', 'upgrade', 'upgrade.html');
    assert.equal(existsSync(upgradeHtmlPath), true, 'upgrade.html must exist');
    const upgradeHtml = readFileSync(upgradeHtmlPath, 'utf-8');

    assert.match(upgradeHtml, /id="upg-plans-grid"/, 'upgrade.html must contain dynamic upg-plans-grid container');
    assert.match(upgradeHtml, /id="upg-checkout-modal"/, 'upgrade.html must contain unified checkout modal');
    assert.doesNotMatch(upgradeHtml, /₹1,590\.00/, 'upgrade.html must not display static preview values (₹1,590.00)');
  });

  await t.test('2. Checkout Orchestration & Razorpay Integration Integrity', () => {
    const upgradeJsPath = join(frontendDir, 'app', 'user', 'upgrade', 'upgrade.js');
    assert.equal(existsSync(upgradeJsPath), true, 'upgrade.js must exist');
    const upgradeJs = readFileSync(upgradeJsPath, 'utf-8');
    const upgradeApiPath = join(frontendDir, 'app', 'user', 'upgrade', 'upgrade.api.js');
    const upgradeApi = readFileSync(upgradeApiPath, 'utf-8');

    // Razorpay SDK integration
    assert.match(upgradeJs, /checkout\.razorpay\.com\/v1\/checkout\.js/, 'upgrade.js must dynamically load official Razorpay SDK');
    assert.match(upgradeJs, /new window\.Razorpay\(/, 'upgrade.js must instantiate Razorpay checkout modal with server order details');
    assert.match(upgradeJs, /payOrder\.checkoutKeyId/, 'upgrade.js must use server-provided checkout key ID, never hardcoding secrets');

    // Server verification after payment callback
    assert.match(upgradeJs, /completeCheckoutSession\(/, 'upgrade.js must verify cryptographic payment signature through backend');
    assert.match(upgradeJs, /razorpay_signature/, 'upgrade.js must submit razorpay_signature for cryptographic validation');
    assert.match(upgradeApi, /verifyProviderStatus:\s*true/, 'upgrade.api.js must require provider-status verification');
    assert.doesNotMatch(upgradeJs, /Default optimistic render/, 'upgrade.js must not fabricate a receipt before verified completion');

    // Safe dismissal and cancellation handling
    assert.match(upgradeJs, /ondismiss:\s*function/, 'upgrade.js must handle Razorpay modal dismissal cleanly without false failure');
    assert.match(upgradeJs, /payment\.failed/, 'upgrade.js must handle Razorpay payment failed events with descriptive explanations');

    // Idempotency key per initiation attempt
    assert.match(upgradeJs, /idempotencyKey/, 'upgrade.js must generate unique idempotency keys for checkout session requests');

    // A financial UI must never invent a subscription, trial, or price after an API failure.
    assert.doesNotMatch(upgradeApi, /return \{ data: \{ plan: 'FREE', status: 'ACTIVE'/,
      'upgrade.api.js must not fabricate a subscription status when the API fails');
    assert.doesNotMatch(upgradeApi, /return \{ success: true, message: '7-Day Free Trial activated successfully!'/,
      'upgrade.api.js must not fabricate subscription activation success');
    assert.doesNotMatch(upgradeJs, /fallbackLocalPreviewEstimate/,
      'upgrade.js must not calculate a client-side fallback price for checkout');
    assert.match(upgradeJs, /renderPreviewUnavailable/,
      'upgrade.js must present a recoverable unavailable state when server pricing fails');
    assert.match(upgradeJs, /proceedBtn\.disabled = true/,
      'upgrade.js must block payment progression until pricing is authoritative');
  });

  await t.test('3. Payment Result States & Pending Recovery Machine', () => {
    const upgradeJsPath = join(frontendDir, 'app', 'user', 'upgrade', 'upgrade.js');
    const upgradeJs = readFileSync(upgradeJsPath, 'utf-8');

    // Stages supported
    assert.match(upgradeJs, /setModalStage\('REVIEW'\)/, 'upgrade.js must support REVIEW stage');
    assert.match(upgradeJs, /setModalStage\('PROCESSING'\)/, 'upgrade.js must support PROCESSING stage');
    assert.match(upgradeJs, /setModalStage\('CONFIRMATION'\)/, 'upgrade.js must support CONFIRMATION stage');

    // Pending polling & settlement tolerance
    assert.match(upgradeJs, /pollPaymentStatus\(/, 'upgrade.js must poll server status for pending payment settlement');
    assert.match(upgradeJs, /COMPLETED|ACTIVATED/, 'upgrade.js must activate paid view only on confirmed server activation');
    assert.match(upgradeJs, /PAYMENT_FAILED|CANCELLED/, 'upgrade.js must display explicit error reason on confirmed failure');

    // Zero-payment immediate fulfillment support
    assert.match(upgradeJs, /zeroPaymentRequired/, 'upgrade.js must support zero-payment / 100% discount instant activation');
  });

  await t.test('4. Subscription Management & Lifecycle Integration', () => {
    const subJsPath = join(frontendDir, 'app', 'user', 'subscription', 'subscription.js');
    assert.equal(existsSync(subJsPath), true, 'subscription.js must exist');
    const subJs = readFileSync(subJsPath, 'utf-8');

    // Authoritative lifecycle endpoints
    assert.match(subJs, /getCurrentSubscription/, 'subscription.js must fetch current authoritative subscription');
    assert.match(subJs, /openPlanChangeModal/, 'subscription.js must support plan change workflow');
    assert.match(subJs, /previewCancellation/, 'subscription.js must preview cancellation terms from server');
    assert.match(subJs, /executeReverseCancellation/, 'subscription.js must support keeping subscription / reversing cancellation');

    const subApiJsPath = join(frontendDir, 'app', 'user', 'subscription', 'subscription.api.js');
    assert.equal(existsSync(subApiJsPath), true, 'subscription.api.js must exist');
    const subApiJs = readFileSync(subApiJsPath, 'utf-8');

    assert.match(subApiJs, /\/api\/v1\/billing\/subscriptions\/lifecycle\/current/, 'subscription.api.js must call canonical lifecycle endpoint');
    assert.match(subApiJs, /\/api\/v1\/billing\/subscriptions\/\$\{subscriptionId\}\/plan-change\/preview/, 'subscription.api.js must preview plan changes');
    assert.match(subApiJs, /\/api\/v1\/billing\/subscriptions\/\$\{subscriptionId\}\/plan-change\/confirm/, 'subscription.api.js must confirm plan changes');
  });

  await t.test('5. Customer Billing Dashboard & Invoice Integration', () => {
    const billingJsPath = join(frontendDir, 'app', 'user', 'billing', 'billing.js');
    assert.equal(existsSync(billingJsPath), true, 'billing.js must exist');
    const billingJs = readFileSync(billingJsPath, 'utf-8');

    // Customer invoice, transaction, and refund controllers
    assert.match(billingJs, /refreshBillingData/, 'billing.js must refresh billing data from server');
    assert.match(billingJs, /loadTransactions/, 'billing.js must load verified transactions');
    assert.match(billingJs, /loadRefunds/, 'billing.js must load refund history');

    const billingApiJsPath = join(frontendDir, 'app', 'user', 'billing', 'billing.api.js');
    assert.equal(existsSync(billingApiJsPath), true, 'billing.api.js must exist');
    const billingApiJs = readFileSync(billingApiJsPath, 'utf-8');

    assert.match(billingApiJs, /\/api\/v1\/billing\/customer\/overview/, 'billing.api.js must call canonical customer overview');
    assert.match(billingApiJs, /\/api\/v1\/billing\/customer\/invoices/, 'billing.api.js must call canonical customer invoices');
    assert.match(billingApiJs, /\/api\/v1\/billing\/customer\/invoices\/\$\{invoiceId\}\/download/, 'billing.api.js must download official invoice PDF');
    assert.match(billingApiJs, /apiClient\.download\(/, 'invoice PDFs must use the centralized authenticated HTTP client');
    assert.doesNotMatch(billingApiJs, /localStorage\.getItem\('hyrr_access_token'\)/, 'invoice download must not bypass refresh, correlation, and authorization handling');
    assert.match(billingApiJs, /\/api\/v1\/billing\/customer\/transactions/, 'billing.api.js must call canonical customer transactions');
    assert.match(billingApiJs, /idempotencyKey/, 'financial refund requests must include an idempotency key');
  });

  await t.test('6. Frontend Security, Zero Secrets & Authorization Enforcement', () => {
    // Check that no secret keys or private credentials exist in client scripts
    const filesToCheck = [
      join(frontendDir, 'src', 'landing', 'pages', 'PricingPage.tsx'),
      join(frontendDir, 'app', 'user', 'upgrade', 'upgrade.js'),
      join(frontendDir, 'app', 'user', 'upgrade', 'upgrade.api.js'),
      join(frontendDir, 'app', 'user', 'subscription', 'subscription.js'),
      join(frontendDir, 'app', 'user', 'subscription', 'subscription.api.js'),
      join(frontendDir, 'app', 'user', 'billing', 'billing.js'),
      join(frontendDir, 'app', 'user', 'billing', 'billing.api.js'),
      join(frontendDir, 'app', 'company-owner', 'business', 'subscription-billing', 'subscription-billing.js'),
      join(frontendDir, 'js', 'api', 'adapters', 'billing.adapter.js')
    ];

    filesToCheck.forEach(file => {
      if (existsSync(file)) {
        const text = readFileSync(file, 'utf-8');
        assert.doesNotMatch(text, /rzp_live_[a-zA-Z0-9]{14,}/, `No live Razorpay secret key allowed in ${file}`);
        assert.doesNotMatch(text, /sk_live_[a-zA-Z0-9]{14,}/, `No live Stripe secret key allowed in ${file}`);
        assert.doesNotMatch(text, /\/internal\//, `No direct calls to internal microservice endpoints allowed in ${file}`);
      }
    });
  });
});

