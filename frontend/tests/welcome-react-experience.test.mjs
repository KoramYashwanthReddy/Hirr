import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { join } from 'node:path';

const frontendDir = process.cwd().endsWith('frontend') ? process.cwd() : join(process.cwd(), 'frontend');
const rootDir = process.cwd().endsWith('frontend') ? join(process.cwd(), '..') : process.cwd();
const welcomeDir = join(frontendDir, 'src', 'features', 'welcome');
const onboardingDir = join(frontendDir, 'src', 'features', 'onboarding');

test('HirrApp React Welcome & Onboarding Feature Test Suite', async (t) => {
  await t.test('1. Feature Folder & Canonical Structure Conformance', () => {
    const requiredFiles = [
      join(welcomeDir, 'api', 'welcome.api.ts'),
      join(welcomeDir, 'components', 'WelcomeHeader.tsx'),
      join(welcomeDir, 'components', 'WelcomeRoleCard.tsx'),
      join(welcomeDir, 'components', 'WelcomePreferences.tsx'),
      join(welcomeDir, 'components', 'WelcomeFooter.tsx'),
      join(welcomeDir, 'data', 'welcome.data.ts'),
      join(welcomeDir, 'hooks', 'useWelcome.ts'),
      join(welcomeDir, 'pages', 'WelcomePage.tsx'),
      join(welcomeDir, 'sections', 'WelcomeCardSection.tsx'),
      join(welcomeDir, 'types', 'welcome.types.ts'),
      join(welcomeDir, 'index.ts'),
      join(onboardingDir, 'api', 'onboarding.api.ts'),
      join(onboardingDir, 'hooks', 'useRoleActivation.ts'),
      join(onboardingDir, 'hooks', 'useCompanyVerification.ts'),
      join(onboardingDir, 'pages', 'RoleActivationPage.tsx'),
      join(onboardingDir, 'pages', 'CompanyVerificationPage.tsx'),
      join(onboardingDir, 'types', 'onboarding.types.ts'),
      join(onboardingDir, 'index.ts'),
    ];

    for (const filePath of requiredFiles) {
      assert.equal(existsSync(filePath), true, `Missing required feature file: ${filePath}`);
    }
  });

  await t.test('2. Strict File Complexity Limits (rules/ui/limits.md)', () => {
    const checks = [
      { path: join(welcomeDir, 'pages', 'WelcomePage.tsx'), max: 80, isPage: true },
      { path: join(welcomeDir, 'sections', 'WelcomeCardSection.tsx'), max: 250 },
      { path: join(welcomeDir, 'components', 'WelcomeHeader.tsx'), max: 250 },
      { path: join(welcomeDir, 'components', 'WelcomeRoleCard.tsx'), max: 250 },
      { path: join(welcomeDir, 'components', 'WelcomePreferences.tsx'), max: 250 },
      { path: join(welcomeDir, 'components', 'WelcomeFooter.tsx'), max: 250 },
      { path: join(welcomeDir, 'hooks', 'useWelcome.ts'), max: 150 },
      { path: join(welcomeDir, 'data', 'welcome.data.ts'), max: 150 },
      { path: join(welcomeDir, 'api', 'welcome.api.ts'), max: 150 },
      { path: join(welcomeDir, 'types', 'welcome.types.ts'), max: 150 },
      { path: join(welcomeDir, 'index.ts'), max: 150 },
      { path: join(onboardingDir, 'pages', 'RoleActivationPage.tsx'), max: 120 },
      { path: join(onboardingDir, 'pages', 'CompanyVerificationPage.tsx'), max: 250 },
      { path: join(onboardingDir, 'hooks', 'useRoleActivation.ts'), max: 150 },
      { path: join(onboardingDir, 'hooks', 'useCompanyVerification.ts'), max: 150 },
      { path: join(onboardingDir, 'api', 'onboarding.api.ts'), max: 150 },
      { path: join(onboardingDir, 'types', 'onboarding.types.ts'), max: 150 },
      { path: join(onboardingDir, 'index.ts'), max: 150 },
    ];

    for (const { path: filePath, max } of checks) {
      const content = readFileSync(filePath, 'utf-8');
      const lines = content.split('\n').length;
      assert.ok(
        lines <= max,
        `File ${filePath} has ${lines} physical lines, exceeding maximum limit of ${max}`
      );
    }
  });

  await t.test('3. Application Routes Integration in routes.tsx (Zero .html in Welcome/Onboarding)', () => {
    const routesContent = readFileSync(join(frontendDir, 'src', 'app', 'routes.tsx'), 'utf-8');
    assert.match(routesContent, /import\s*\{\s*WelcomePage\s*\}\s*from\s*'\.\.\/features\/welcome'/);
    assert.match(routesContent, /import\s*\{\s*RoleActivationPage,\s*CompanyVerificationPage\s*\}\s*from\s*'\.\.\/features\/onboarding'/);
    assert.match(routesContent, /path="\/welcome"/);
    assert.match(routesContent, /path="\/onboarding"/);
    assert.match(routesContent, /path="\/onboarding\/role-activation"/);
    assert.match(routesContent, /path="\/onboarding\/verification"/);
    assert.doesNotMatch(routesContent, /path="\/welcome\.html"/);
    assert.doesNotMatch(routesContent, /path="\/onboarding\.html"/);
  });

  await t.test('4. Complete Elimination of Legacy Onboarding HTML, CSS, JS Files', () => {
    const legacyFiles = [
      join(frontendDir, 'app', 'onboarding', 'index.html'),
      join(frontendDir, 'app', 'onboarding', 'style.css'),
      join(frontendDir, 'app', 'onboarding', 'script.js'),
      join(frontendDir, 'app', 'onboarding', 'api.js'),
      join(frontendDir, 'app', 'onboarding', 'role-activation.html'),
      join(frontendDir, 'app', 'onboarding', 'role-activation.css'),
      join(frontendDir, 'app', 'onboarding', 'role-activation.js'),
      join(frontendDir, 'app', 'onboarding', 'verification.html'),
      join(frontendDir, 'app', 'onboarding', 'verification.css'),
      join(frontendDir, 'app', 'onboarding', 'verification.js'),
    ];

    for (const legacyPath of legacyFiles) {
      assert.equal(
        existsSync(legacyPath),
        false,
        `Legacy file should have been deleted: ${legacyPath}`
      );
    }
  });

  await t.test('5. One-Time Welcome Invariant Enforcement', () => {
    const hookContent = readFileSync(join(welcomeDir, 'hooks', 'useWelcome.ts'), 'utf-8');
    assert.match(hookContent, /hyrr_welcome_completed_/, 'Hook must check user-specific completion flag');
    assert.match(hookContent, /statusRes\.data\?\.status === 'COMPLETED'/, 'Hook must check backend onboarding status');
    assert.match(hookContent, /welcomeApi\.completeOnboarding\(\)/, 'Hook must invoke backend completion API');
    assert.match(hookContent, /localStorage\.setItem\(`hyrr_welcome_completed_\$\{user\.id\}`,\s*'true'\)/, 'Hook must mark completion locally');
  });

  await t.test('6. Spring Boot WebMvcConfig SPA Routing', () => {
    const mvcConfigPath = join(rootDir, 'src', 'main', 'java', 'com', 'hyrrapp', 'config', 'WebMvcConfig.java');
    const mvcContent = readFileSync(mvcConfigPath, 'utf-8');
    assert.match(mvcContent, /addRoute\(registry,\s*"\/welcome",\s*"\/dist\/index\.html"\)/);
    assert.match(mvcContent, /addRoute\(registry,\s*"\/onboarding",\s*"\/dist\/index\.html"\)/);
    assert.match(mvcContent, /addRoute\(registry,\s*"\/onboarding\/role-activation",\s*"\/dist\/index\.html"\)/);
    assert.match(mvcContent, /addRoute\(registry,\s*"\/onboarding\/verification",\s*"\/dist\/index\.html"\)/);
  });
});
