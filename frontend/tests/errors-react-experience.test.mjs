import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, existsSync } from 'node:fs';
import { join } from 'node:path';

test('HirrApp React Error Pages & Error Experience Test Suite', async (t) => {
  const frontendDir = existsSync(join(process.cwd(), 'frontend'))
    ? join(process.cwd(), 'frontend')
    : process.cwd();

  const errorsDir = join(frontendDir, 'src', 'features', 'errors');

  await t.test('1. Feature Folder & File Structure Conformance (rules/ui/folder-structure.md)', () => {
    assert.equal(existsSync(errorsDir), true, 'frontend/src/features/errors must exist');

    const requiredFiles = [
      join(errorsDir, 'api', 'errors.api.ts'),
      join(errorsDir, 'components', 'ErrorCard.tsx'),
      join(errorsDir, 'components', 'ErrorIconBadge.tsx'),
      join(errorsDir, 'components', 'ErrorActions.tsx'),
      join(errorsDir, 'components', 'ErrorHeader.tsx'),
      join(errorsDir, 'components', 'ErrorFooter.tsx'),
      join(errorsDir, 'components', 'ErrorBoundary.tsx'),
      join(errorsDir, 'data', 'errors.data.ts'),
      join(errorsDir, 'hooks', 'useErrorPage.ts'),
      join(errorsDir, 'pages', 'BadRequestPage.tsx'),
      join(errorsDir, 'pages', 'UnauthorizedPage.tsx'),
      join(errorsDir, 'pages', 'ForbiddenPage.tsx'),
      join(errorsDir, 'pages', 'NotFoundPage.tsx'),
      join(errorsDir, 'pages', 'RateLimitedPage.tsx'),
      join(errorsDir, 'pages', 'ServerErrorPage.tsx'),
      join(errorsDir, 'pages', 'ServiceUnavailablePage.tsx'),
      join(errorsDir, 'pages', 'GenericErrorPage.tsx'),
      join(errorsDir, 'sections', 'ErrorViewSection.tsx'),
      join(errorsDir, 'styles', 'errors.styles.ts'),
      join(errorsDir, 'types', 'errors.types.ts'),
      join(errorsDir, 'index.ts'),
    ];

    requiredFiles.forEach((file) => {
      assert.equal(existsSync(file), true, `Required file ${file} must exist`);
    });
  });

  await t.test('2. File Complexity Limits (rules/ui/limits.md)', () => {
    const checkFile = (filePath, maxLines, isPage = false) => {
      const content = readFileSync(filePath, 'utf-8');
      const lines = content.split('\n').length;
      assert.ok(
        lines <= maxLines,
        `File ${filePath} has ${lines} lines, exceeding max allowed ${maxLines}`
      );
      assert.equal(
        content.includes(': any') || content.includes('as any'),
        false,
        `File ${filePath} must not contain raw any types`
      );
    };

    // Components <= 250
    checkFile(join(errorsDir, 'components', 'ErrorCard.tsx'), 250);
    checkFile(join(errorsDir, 'components', 'ErrorIconBadge.tsx'), 250);
    checkFile(join(errorsDir, 'components', 'ErrorActions.tsx'), 250);
    checkFile(join(errorsDir, 'components', 'ErrorHeader.tsx'), 250);
    checkFile(join(errorsDir, 'components', 'ErrorFooter.tsx'), 250);
    checkFile(join(errorsDir, 'components', 'ErrorBoundary.tsx'), 250);
    checkFile(join(errorsDir, 'sections', 'ErrorViewSection.tsx'), 250);

    // Pages <= 80
    checkFile(join(errorsDir, 'pages', 'BadRequestPage.tsx'), 80, true);
    checkFile(join(errorsDir, 'pages', 'UnauthorizedPage.tsx'), 80, true);
    checkFile(join(errorsDir, 'pages', 'ForbiddenPage.tsx'), 80, true);
    checkFile(join(errorsDir, 'pages', 'NotFoundPage.tsx'), 80, true);
    checkFile(join(errorsDir, 'pages', 'RateLimitedPage.tsx'), 80, true);
    checkFile(join(errorsDir, 'pages', 'ServerErrorPage.tsx'), 80, true);
    checkFile(join(errorsDir, 'pages', 'ServiceUnavailablePage.tsx'), 80, true);
    checkFile(join(errorsDir, 'pages', 'GenericErrorPage.tsx'), 80, true);

    // Hooks & Utilities <= 150
    checkFile(join(errorsDir, 'hooks', 'useErrorPage.ts'), 150);
    checkFile(join(errorsDir, 'api', 'errors.api.ts'), 150);
    checkFile(join(errorsDir, 'styles', 'errors.styles.ts'), 150);
  });

  await t.test('3. Application Routes Integration', () => {
    const routesPath = join(frontendDir, 'src', 'app', 'routes.tsx');
    const routesContent = readFileSync(routesPath, 'utf-8');

    const expectedRoutes = [
      '/400',
      '/401',
      '/403',
      '/404',
      '/429',
      '/500',
      '/503',
      '/error',
      '/unauthorized',
      '/forbidden',
    ];

    expectedRoutes.forEach((route) => {
      assert.ok(
        routesContent.includes(`path="${route}"`),
        `routes.tsx must contain path="${route}"`
      );
    });

    // Check wildcard fallback
    assert.match(
      routesContent,
      /path="\*"\s+element={<NotFoundPage\s*\/>}/,
      'routes.tsx must route wildcard * to NotFoundPage'
    );
  });

  await t.test('4. Accessibility, Semantic Landmarks & Clean Error Presentation', () => {
    const sectionPath = join(errorsDir, 'sections', 'ErrorViewSection.tsx');
    const sectionContent = readFileSync(sectionPath, 'utf-8');
    assert.match(sectionContent, /role="main"/, 'ErrorViewSection must have role="main"');
    assert.match(sectionContent, /id="main-content"/, 'ErrorViewSection must target #main-content');

    const cardPath = join(errorsDir, 'components', 'ErrorCard.tsx');
    const cardContent = readFileSync(cardPath, 'utf-8');
    assert.match(cardContent, /aria-labelledby="error-card-title"/, 'ErrorCard must have aria-labelledby');
    assert.match(cardContent, /id="error-card-title"/, 'ErrorCard heading must have matching id');

    const iconPath = join(errorsDir, 'components', 'ErrorIconBadge.tsx');
    const iconContent = readFileSync(iconPath, 'utf-8');
    assert.match(iconContent, /aria-hidden="true"/, 'Decorative error icons must have aria-hidden="true"');
  });

  await t.test('5. Complete Elimination of Legacy Error HTML Files', () => {
    assert.equal(
      existsSync(join(frontendDir, '401.html')),
      false,
      'frontend/401.html must be completely removed'
    );
    assert.equal(
      existsSync(join(frontendDir, '404.html')),
      false,
      'frontend/404.html must be completely removed'
    );
    assert.equal(
      existsSync(join(frontendDir, '500.html')),
      false,
      'frontend/500.html must be completely removed'
    );
  });
});
