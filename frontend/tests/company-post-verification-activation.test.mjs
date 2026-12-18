import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readFileSync, readdirSync } from 'node:fs';
import { join } from 'node:path';

const frontendDir = process.cwd().endsWith('frontend') ? process.cwd() : join(process.cwd(), 'frontend');
const onboardingDir = join(frontendDir, 'src', 'features', 'onboarding');
const compDir = join(onboardingDir, 'components');
const activationDir = join(compDir, 'activation');
const apiFile = join(onboardingDir, 'api', 'post-verification.api.ts');
const modalFile = join(compDir, 'PostVerificationActivationModal.tsx');
const pageFile = join(onboardingDir, 'pages', 'CompanyVerificationPage.tsx');

test('Post-Verification Enterprise Activation Workflow Test Suite', async (t) => {
  await t.test('1. Architecture & Component File Structure Conformance', () => {
    const requiredFiles = [
      apiFile,
      modalFile,
      pageFile,
      join(activationDir, 'ActivationHeader.tsx'),
      join(activationDir, 'ActivationPlanStep.tsx'),
      join(activationDir, 'ActivationRoleStep.tsx'),
      join(activationDir, 'ActivationSecurityStep.tsx'),
      join(activationDir, 'ActivationCompleteStep.tsx'),
    ];

    for (const file of requiredFiles) {
      assert.equal(existsSync(file), true, `Required file must exist: ${file}`);
    }
  });

  await t.test('2. Strict File Complexity Limits (<= 250 physical lines)', () => {
    const checkDir = (dir) => {
      const files = readdirSync(dir).filter((f) => f.endsWith('.tsx'));
      for (const f of files) {
        const fullPath = join(dir, f);
        const lines = readFileSync(fullPath, 'utf-8').split(/\r?\n/).length;
        assert.ok(
          lines <= 250,
          `File ${f} in ${dir} exceeds 250 physical lines limit: actual ${lines} lines`
        );
      }
    };

    checkDir(compDir);
    checkDir(activationDir);
  });

  await t.test('3. Dynamic Plan Selection & Billing Tier Conformance', () => {
    const apiSrc = readFileSync(apiFile, 'utf-8');
    assert.ok(apiSrc.includes('fetchPlans'), 'Must provide dynamic fetchPlans API function');
    assert.ok(apiSrc.includes('/api/v1/billing/plans'), 'Must query billing plans API endpoint');
    assert.ok(apiSrc.includes('ENTERPRISE_FALLBACK_PLANS'), 'Must supply robust enterprise fallback plans');

    const planStepSrc = readFileSync(join(activationDir, 'ActivationPlanStep.tsx'), 'utf-8');
    assert.ok(planStepSrc.includes('billingInterval'), 'Must handle monthly/annual interval toggle');
    assert.ok(planStepSrc.includes('Save 20%'), 'Must offer annual billing incentive');
    assert.ok(planStepSrc.includes('onSelectPlanId'), 'Must allow dynamic plan selection');
  });

  await t.test('4. Role Selection & Department Attestation Conformance', () => {
    const roleStepSrc = readFileSync(join(activationDir, 'ActivationRoleStep.tsx'), 'utf-8');
    assert.ok(roleStepSrc.includes('COMPANY_OWNER'), 'Must support Company Owner role');
    assert.ok(roleStepSrc.includes('COMPANY_ADMIN'), 'Must support Company Admin role');
    assert.ok(roleStepSrc.includes('RECRUITER'), 'Must support Recruiter role');
    assert.ok(roleStepSrc.includes('HIRING_MANAGER'), 'Must support Hiring Manager role');
    assert.ok(roleStepSrc.includes('INTERVIEWER'), 'Must support Interviewer role');
    assert.ok(roleStepSrc.includes('department'), 'Must capture department attestation');
    assert.ok(roleStepSrc.includes('jobTitle'), 'Must capture professional title');
  });

  await t.test('5. NIST SP 800-63B Password Validation & Secure Argon2id Updating', () => {
    const secStepSrc = readFileSync(join(activationDir, 'ActivationSecurityStep.tsx'), 'utf-8');
    assert.ok(secStepSrc.includes('15 - 128 characters'), 'Must enforce NIST 15-character minimum');
    assert.ok(secStepSrc.includes('Argon2id'), 'Must communicate Argon2id enterprise security backing');
    assert.ok(secStepSrc.includes('currentPassword'), 'Must require current password verification');
    assert.ok(secStepSrc.includes('confirmPassword'), 'Must require matching password confirmation');

    const modalSrc = readFileSync(modalFile, 'utf-8');
    assert.ok(modalSrc.includes('hasMinLength'), 'Modal must evaluate minimum length');
    assert.ok(modalSrc.includes('isNotCommon'), 'Modal must block weak common passwords');

    const apiSrc = readFileSync(apiFile, 'utf-8');
    assert.ok(apiSrc.includes('/api/users/me/password'), 'Must call backend password update endpoint');
    assert.ok(apiSrc.includes('getCsrfHeaders'), 'Must attach anti-CSRF protection tokens');
  });

  await t.test('6. Dynamic Respective Role Workspace Routing', () => {
    const apiSrc = readFileSync(apiFile, 'utf-8');
    assert.ok(apiSrc.includes('getRoleWorkspaceUrl'), 'Must provide role workspace resolver');
    assert.ok(apiSrc.includes('/app/company-owner/dashboard/dashboard.html'), 'Must route Company Owner');
    assert.ok(apiSrc.includes('/app/company-admin/'), 'Must route Company Admin');
    assert.ok(apiSrc.includes('/app/recruiter/'), 'Must route Recruiter');
    assert.ok(apiSrc.includes('/app/hiring-manager/'), 'Must route Hiring Manager');
    assert.ok(apiSrc.includes('/app/interviewer/'), 'Must route Interviewer');

    const completeStepSrc = readFileSync(join(activationDir, 'ActivationCompleteStep.tsx'), 'utf-8');
    assert.ok(completeStepSrc.includes('Enter') && completeStepSrc.includes('Workspace'), 'Must show role-specific workspace launch button');
  });

  await t.test('7. Verification Page 100% Celebration & Activation Modal Hook', () => {
    const pageSrc = readFileSync(pageFile, 'utf-8');
    assert.ok(pageSrc.includes('PostVerificationActivationModal'), 'Page must integrate PostVerificationActivationModal');
    assert.ok(pageSrc.includes('isActivationModalOpen'), 'Page must manage activation modal state');
    assert.ok(pageSrc.includes('onConfigurePlan') || pageSrc.includes('onActivateWorkspace'), 'Page must offer activation trigger hook on 100%');
    assert.ok(pageSrc.includes('hyrr_post_verification_completed'), 'Page must verify activation completion before workspace entry');
  });
});
