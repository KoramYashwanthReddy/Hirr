import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readFileSync, readdirSync } from 'node:fs';
import { join } from 'node:path';

const frontendDir = process.cwd().endsWith('frontend') ? process.cwd() : join(process.cwd(), 'frontend');
const authDir = join(frontendDir, 'src', 'features', 'auth');

test('HirrApp React Auth & Login Feature Test Suite', async (t) => {
  await t.test('1. Feature Folder & File Structure Conformance', () => {
    const requiredFiles = [
      join(authDir, 'api', 'auth.api.ts'),
      join(authDir, 'api', 'register.api.ts'),
      join(authDir, 'api', 'password-reset.api.ts'),
      join(authDir, 'components', 'AuthHeader.tsx'),
      join(authDir, 'components', 'LoginForm.tsx'),
      join(authDir, 'components', 'RegisterForm.tsx'),
      join(authDir, 'components', 'RegisterOtpStep.tsx'),
      join(authDir, 'components', 'RegisterCompleteStep.tsx'),
      join(authDir, 'components', 'PasswordStrengthMeter.tsx'),
      join(authDir, 'components', 'SocialLoginButtons.tsx'),
      join(authDir, 'components', 'TwoFactorChallenge.tsx'),
      join(authDir, 'components', 'AuthFooter.tsx'),
      join(authDir, 'components', 'ForgotPasswordForm.tsx'),
      join(authDir, 'components', 'ForgotPasswordSuccess.tsx'),
      join(authDir, 'components', 'ResetPasswordForm.tsx'),
      join(authDir, 'components', 'ResetPasswordSuccessModal.tsx'),
      join(authDir, 'components', 'InvalidResetToken.tsx'),
      join(authDir, 'data', 'auth.data.ts'),
      join(authDir, 'hooks', 'useLoginForm.ts'),
      join(authDir, 'hooks', 'useRegisterForm.ts'),
      join(authDir, 'hooks', 'useForgotPasswordForm.ts'),
      join(authDir, 'hooks', 'useResetPasswordForm.ts'),
      join(authDir, 'pages', 'LoginPage.tsx'),
      join(authDir, 'pages', 'RegisterPage.tsx'),
      join(authDir, 'pages', 'ForgotPasswordPage.tsx'),
      join(authDir, 'pages', 'ResetPasswordPage.tsx'),
      join(authDir, 'pages', 'TwoFactorPage.tsx'),
      join(authDir, 'sections', 'AuthCardSection.tsx'),
      join(authDir, 'sections', 'RegisterCardSection.tsx'),
      join(authDir, 'sections', 'ForgotPasswordCardSection.tsx'),
      join(authDir, 'sections', 'ResetPasswordCardSection.tsx'),
      join(authDir, 'styles', 'auth.styles.ts'),
      join(authDir, 'types', 'auth.types.ts'),
      join(authDir, 'index.ts'),
    ];

    for (const filePath of requiredFiles) {
      assert.equal(existsSync(filePath), true, `Missing required auth feature file: ${filePath}`);
    }
  });

  await t.test('2. File Complexity Limits (rules/ui/limits.md)', () => {
    const scanDir = (dir) => {
      const entries = readdirSync(dir, { withFileTypes: true });
      for (const entry of entries) {
        const fullPath = join(dir, entry.name);
        if (entry.isDirectory()) {
          scanDir(fullPath);
        } else if (entry.name.endsWith('.tsx') || entry.name.endsWith('.ts')) {
          const content = readFileSync(fullPath, 'utf-8');
          const lines = content.split('\n').length;

          // Zero any invariant
          assert.equal(
            /\bany\b/.test(content.replace(/\/\*[\s\S]*?\*\/|\/\/.*/g, '')),
            false,
            `File ${entry.name} must not contain raw 'any' types`
          );

          if (
            entry.name === 'LoginPage.tsx' ||
            entry.name === 'RegisterPage.tsx' ||
            entry.name === 'ForgotPasswordPage.tsx' ||
            entry.name === 'ResetPasswordPage.tsx' ||
            entry.name === 'TwoFactorPage.tsx'
          ) {
            assert.ok(lines <= 80, `${entry.name} must be <= 80 lines (current: ${lines})`);
          } else if (entry.name.endsWith('.tsx')) {
            assert.ok(lines <= 250, `${entry.name} must be <= 250 lines (current: ${lines})`);
          } else if (entry.name.endsWith('.ts')) {
            assert.ok(lines <= 150, `${entry.name} must be <= 150 lines (current: ${lines})`);
          }
        }
      }
    };
    scanDir(authDir);
  });

  await t.test('3. Application Routes Integration', () => {
    const routesFilePath = join(frontendDir, 'src', 'app', 'routes.tsx');
    const routesContent = readFileSync(routesFilePath, 'utf-8');

    assert.match(routesContent, /LoginPage/, 'routes.tsx must import LoginPage');
    assert.match(routesContent, /RegisterPage/, 'routes.tsx must import RegisterPage');
    assert.match(routesContent, /ForgotPasswordPage/, 'routes.tsx must import ForgotPasswordPage');
    assert.match(routesContent, /ResetPasswordPage/, 'routes.tsx must import ResetPasswordPage');
    assert.match(routesContent, /TwoFactorPage/, 'routes.tsx must import TwoFactorPage');
    assert.match(routesContent, /path="\/login"[^>]*element={<LoginPage/, 'routes.tsx must route /login to LoginPage');
    assert.match(routesContent, /path="\/auth\/login"[^>]*element={<LoginPage/, 'routes.tsx must route /auth/login to LoginPage');
    assert.match(routesContent, /path="\/register"[^>]*element={<RegisterPage/, 'routes.tsx must route /register to RegisterPage');
    assert.match(routesContent, /path="\/auth\/register"[^>]*element={<RegisterPage/, 'routes.tsx must route /auth/register to RegisterPage');
    assert.match(routesContent, /path="\/forgot-password"[^>]*element={<ForgotPasswordPage/, 'routes.tsx must route /forgot-password to ForgotPasswordPage');
    assert.match(routesContent, /path="\/auth\/forgot-password"[^>]*element={<ForgotPasswordPage/, 'routes.tsx must route /auth/forgot-password to ForgotPasswordPage');
    assert.match(routesContent, /path="\/reset-password"[^>]*element={<ResetPasswordPage/, 'routes.tsx must route /reset-password to ResetPasswordPage');
    assert.match(routesContent, /path="\/auth\/reset-password"[^>]*element={<ResetPasswordPage/, 'routes.tsx must route /auth/reset-password to ResetPasswordPage');
    assert.match(routesContent, /path="\/auth\/2fa"[^>]*element={<TwoFactorPage/, 'routes.tsx must route /auth/2fa to TwoFactorPage');
    assert.match(routesContent, /path="\/2fa"[^>]*element={<TwoFactorPage/, 'routes.tsx must route /2fa to TwoFactorPage');
  });

  await t.test('4. Accessibility, Semantic Landmarks & Clean Form Structure', () => {
    const loginFormPath = join(authDir, 'components', 'LoginForm.tsx');
    const loginFormContent = readFileSync(loginFormPath, 'utf-8');
    assert.match(loginFormContent, /role="alert"/, 'LoginForm must provide an alert role for errors');
    assert.match(loginFormContent, /htmlFor="login-email-input"/, 'Email input must have associated label');
    assert.match(loginFormContent, /htmlFor="login-pass-input"/, 'Password input must have associated label');

    const regFormPath = join(authDir, 'components', 'RegisterForm.tsx');
    const regFormContent = readFileSync(regFormPath, 'utf-8');
    assert.match(regFormContent, /htmlFor="reg-email-input"/, 'Register email input must have associated label');
    assert.match(regFormContent, /htmlFor="reg-pass-input"/, 'Register password input must have associated label');
    assert.match(regFormContent, /htmlFor="reg-confirm-input"/, 'Register confirm input must have associated label');

    const loginPagePath = join(authDir, 'pages', 'LoginPage.tsx');
    const loginPageContent = readFileSync(loginPagePath, 'utf-8');
    assert.equal(loginPageContent.includes('ComplianceBadges'), false, 'LoginPage must not render ComplianceBadges');

    const strengthMeterPath = join(authDir, 'components', 'PasswordStrengthMeter.tsx');
    const strengthMeterContent = readFileSync(strengthMeterPath, 'utf-8');
    assert.match(strengthMeterContent, /if\s*\(!visible\)\s*return null/, 'PasswordStrengthMeter must honor its visibility state');
    assert.match(strengthMeterContent, /15–256 characters/, 'Password feedback must match the server password length policy');
    assert.match(strengthMeterContent, /password managers are supported/, 'Password feedback must support password managers and passphrases');

    const sixDigitOtpPath = join(authDir, 'components', 'SixDigitOtpInput.tsx');
    assert.equal(existsSync(sixDigitOtpPath), true, 'SixDigitOtpInput.tsx must exist');
    const sixDigitOtpContent = readFileSync(sixDigitOtpPath, 'utf-8');
    assert.match(sixDigitOtpContent, /maxLength=\{1\}/, 'SixDigitOtpInput must enforce 1 character per box');
    assert.match(sixDigitOtpContent, /autoComplete="one-time-code"/, 'SixDigitOtpInput must support one-time-code autocomplete');

    const regOtpStepPath = join(authDir, 'components', 'RegisterOtpStep.tsx');
    const regOtpStepContent = readFileSync(regOtpStepPath, 'utf-8');
    assert.match(regOtpStepContent, /<SixDigitOtpInput/, 'RegisterOtpStep must render SixDigitOtpInput');
    assert.equal(regOtpStepContent.includes('Verification code:'), false, 'RegisterOtpStep must never display plain-text OTP code on UI');

    const useRegFormPath = join(authDir, 'hooks', 'useRegisterForm.ts');
    const useRegFormContent = readFileSync(useRegFormPath, 'utf-8');
    assert.equal(useRegFormContent.includes('setOtp(String(res.data.generatedCode))'), false, 'useRegisterForm must not auto-fill generated OTP code');

    const forgotFormPath = join(authDir, 'components', 'ForgotPasswordForm.tsx');
    assert.equal(existsSync(forgotFormPath), true, 'ForgotPasswordForm.tsx must exist');
    const forgotContent = readFileSync(forgotFormPath, 'utf-8');
    assert.match(forgotContent, /htmlFor="forgot-email"/, 'Forgot password email must have associated label');

    const resetFormPath = join(authDir, 'components', 'ResetPasswordForm.tsx');
    assert.equal(existsSync(resetFormPath), true, 'ResetPasswordForm.tsx must exist');
    const resetContent = readFileSync(resetFormPath, 'utf-8');
    assert.match(resetContent, /htmlFor="new-password"/, 'Reset new password must have associated label');
    assert.match(resetContent, /htmlFor="confirm-new-password"/, 'Reset confirm password must have associated label');
  });

  await t.test('5. Complete Elimination of Legacy Auth HTML/CSS/JS Files', () => {
    const legacyLoginDir = join(frontendDir, 'auth', 'login');
    assert.equal(
      existsSync(legacyLoginDir),
      false,
      'frontend/auth/login directory must be completely removed in favor of React'
    );

    const legacyRegisterDir = join(frontendDir, 'auth', 'register');
    assert.equal(
      existsSync(legacyRegisterDir),
      false,
      'frontend/auth/register directory must be completely removed in favor of React'
    );

    const legacyForgotDir = join(frontendDir, 'auth', 'forgot-password');
    assert.equal(
      existsSync(legacyForgotDir),
      false,
      'frontend/auth/forgot-password directory must be completely removed in favor of React'
    );

    const legacyResetDir = join(frontendDir, 'auth', 'reset-password');
    assert.equal(
      existsSync(legacyResetDir),
      false,
      'frontend/auth/reset-password directory must be completely removed in favor of React'
    );

    const legacy2faDir = join(frontendDir, 'auth', '2fa');
    assert.equal(
      existsSync(legacy2faDir),
      false,
      'frontend/auth/2fa directory must be completely removed in favor of React'
    );

    const authDataPath = join(authDir, 'data', 'auth.data.ts');
    assert.equal(existsSync(authDataPath), true, 'auth.data.ts must exist');

    const authDataContent = readFileSync(authDataPath, 'utf-8');
    assert.match(authDataContent, /SUPPORT_AGENT/, 'auth.data.ts must retain role routing');
  });

  await t.test('6. Password Reset API Contract Integration', () => {
    const apiPath = join(authDir, 'api', 'password-reset.api.ts');
    assert.equal(existsSync(apiPath), true, 'password-reset.api.ts must exist');
    const apiContent = readFileSync(apiPath, 'utf-8');
    assert.match(apiContent, /\/api\/auth\/forgot-password/, 'API must target /api/auth/forgot-password');
    assert.match(apiContent, /\/api\/auth\/reset-password/, 'API must target /api/auth/reset-password');
  });

  await t.test('7. Apple form-post handoff consumes an opaque one-time exchange', () => {
    const callback = readFileSync(join(authDir, 'pages', 'OAuthCallbackPage.tsx'), 'utf-8');
    const oauthApi = readFileSync(join(authDir, 'api', 'oauth.api.ts'), 'utf-8');
    assert.match(callback, /oauth_handoff/);
    assert.match(callback, /history\.replaceState/);
    assert.match(callback, /consumeOAuthHandoff\(provider\)/);
    assert.match(oauthApi, /\/handoff/);
    assert.doesNotMatch(oauthApi, /localStorage\.setItem\(['"](?:hyrr_refresh_token|refresh_token)/);
  });
});
