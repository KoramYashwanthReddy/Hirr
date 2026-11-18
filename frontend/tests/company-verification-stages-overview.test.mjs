import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readFileSync, readdirSync } from 'node:fs';
import { join } from 'node:path';

const frontendDir = process.cwd().endsWith('frontend') ? process.cwd() : join(process.cwd(), 'frontend');
const onboardingDir = join(frontendDir, 'src', 'features', 'onboarding');
const compDir = join(onboardingDir, 'components');

test('Company Verification Stages & Overview Feature Test Suite', async (t) => {
  await t.test('1. Component Files & Structure Conformance', () => {
    const requiredFiles = [
      join(compDir, 'VerificationStagesTab.tsx'),
      join(compDir, 'VerificationStagesSidebar.tsx'),
      join(compDir, 'VerificationStageFormModal.tsx'),
      join(compDir, 'VerificationStageOverviewView.tsx'),
      join(compDir, 'VerificationStageDetailView.tsx'),
      join(compDir, 'VerificationStageFilledDataCard.tsx'),
      join(compDir, 'VerificationStageAdminReviewCard.tsx'),
      join(compDir, 'VerificationOverviewStagesCard.tsx'),
      join(compDir, 'VerificationOverviewGovernanceCard.tsx'),
      join(compDir, 'VerificationOverviewMilestonesCard.tsx'),
      join(compDir, 'VerificationOverviewTab.tsx'),
      join(onboardingDir, 'data', 'verificationStages.data.ts'),
      join(onboardingDir, 'pages', 'CompanyVerificationPage.tsx'),
      join(onboardingDir, 'index.ts'),
    ];

    for (const file of requiredFiles) {
      assert.equal(existsSync(file), true, `Required file must exist: ${file}`);
    }
  });

  await t.test('2. File Complexity Limits Conformance (rules/ui/limits.md <= 250 lines)', () => {
    const files = readdirSync(compDir).filter((f) => f.endsWith('.tsx'));
    for (const f of files) {
      const fullPath = join(compDir, f);
      const lines = readFileSync(fullPath, 'utf-8').split(/\r?\n/).length;
      assert.ok(
        lines <= 250,
        `File ${f} exceeds 250 physical lines limit: actual ${lines} lines`
      );
    }
  });

  await t.test('3. Left-Side Stage Buttons Sidebar Navigation', () => {
    const navSrc = readFileSync(join(compDir, 'VerificationNavTabs.tsx'), 'utf-8');
    assert.ok(navSrc.includes("onTabChange('stages')"), 'Must contain Overview selector button');
    assert.ok(navSrc.includes('STAGES_NAV_ITEMS.map'), 'Must map over all sequential stages');
    assert.ok(navSrc.includes('All Stages Overview'), 'Must have All Stages Overview label');
    assert.ok(navSrc.includes('onOpenStageFormModal'), 'Must support triggering stage form modal');

    const tabSrc = readFileSync(join(compDir, 'VerificationStagesTab.tsx'), 'utf-8');
    assert.ok(tabSrc.includes('VerificationStageFormModal'), 'Tab must embed form pop-up modal');
  });

  await t.test('4. Stage Overview View displays Telemetry, Progress & Stage Cards', () => {
    const overviewSrc = readFileSync(join(compDir, 'VerificationStageOverviewView.tsx'), 'utf-8');
    assert.ok(overviewSrc.includes('Statutory Workflow Stages Overview'), 'Must have overview title');
    assert.ok(overviewSrc.includes('progressPercent'), 'Must compute overall completion percentage');
    assert.ok(overviewSrc.includes('stageList.map'), 'Must render cards for each stage');
    assert.ok(overviewSrc.includes('ADMIN REVIEW'), 'Must display admin review summary snippet on cards');
    assert.ok(overviewSrc.includes('onSelectStage'), 'Must allow user to click into any stage');
  });

  await t.test('5. Filled Data Card displays submitted entity details and documents', () => {
    const filledSrc = readFileSync(join(compDir, 'VerificationStageFilledDataCard.tsx'), 'utf-8');
    assert.ok(filledSrc.includes('Data Submitted for Stage'), 'Must show stage data title');
    assert.ok(filledSrc.includes('fields.map'), 'Must render submitted fields grid');
    assert.ok(filledSrc.includes('Attached Verification Evidence'), 'Must render attached evidence subsection');
    assert.ok(filledSrc.includes('doc.status'), 'Must show document status badge');
  });

  await t.test('6. Admin Review Card displays reviewer feedback & Pop-up form trigger', () => {
    const reviewSrc = readFileSync(join(compDir, 'VerificationStageAdminReviewCard.tsx'), 'utf-8');
    assert.ok(reviewSrc.includes('Statutory Decisions'), 'Must have admin review title');
    assert.ok(reviewSrc.includes('stage.reviewerName'), 'Must display reviewer name');
    assert.ok(reviewSrc.includes('stage.reviewNotes'), 'Must display official compliance remarks');
    assert.ok(reviewSrc.includes('modificationsRequested'), 'Must support displaying requested modifications');
    assert.ok(reviewSrc.includes('onOpenFormModal'), 'Must support pop-up modal trigger');
    assert.ok(reviewSrc.includes('stage.history'), 'Must support stage review audit history');
  });

  await t.test('7. Stage Form Pop-up Modal provides dynamic fields and submission', () => {
    const modalSrc = readFileSync(join(compDir, 'VerificationStageFormModal.tsx'), 'utf-8');
    assert.ok(modalSrc.includes('Modifications Form'), 'Must have modal form title');
    assert.ok(modalSrc.includes('stage.reviewNotes'), 'Must display compliance officer remarks');
    assert.ok(modalSrc.includes('formFields'), 'Must have dynamic form fields for stage');
    assert.ok(modalSrc.includes('responseNote'), 'Must have response / clarification note input');
    assert.ok(modalSrc.includes('selectedFile'), 'Must support attaching evidence document');
    assert.ok(modalSrc.includes('Save & Submit Modifications') || modalSrc.includes('Save &amp; Submit Modifications'), 'Must have submit button');
  });

  await t.test('8. Verification Overview Tab integrates Stages Status Card', () => {
    const overviewTabSrc = readFileSync(join(compDir, 'VerificationOverviewTab.tsx'), 'utf-8');
    assert.ok(overviewTabSrc.includes('VerificationOverviewStagesCard'), 'Must integrate stages status card');
    assert.ok(overviewTabSrc.includes('VerificationAdminProfileCard'), 'Must include admin profile card');
    assert.ok(overviewTabSrc.includes('VerificationEntityDossierCard'), 'Must include entity dossier card');
    assert.ok(overviewTabSrc.includes('VerificationOverviewGovernanceCard'), 'Must include governance card');
    assert.ok(overviewTabSrc.includes('VerificationOverviewMilestonesCard'), 'Must include milestones card');
  });
});
