// SRUI-28: Accessibility & Usability Consistency (Support React Shell & Widgets)
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { SUPPORT_ROLES_ROOT } from './helpers/support-react-contract.mjs';

test('SRUI-28: SupportShell Provides Skip Link, Nav Landmark & Focus Styles', () => {
  const shell = fs.readFileSync(path.join(SUPPORT_ROLES_ROOT, 'common', 'components', 'SupportShell.tsx'), 'utf8');
  const css = fs.readFileSync(path.join(SUPPORT_ROLES_ROOT, 'common', 'styles', 'support-portal.css'), 'utf8');
  assert.ok(shell.includes('support-skip-link') && shell.includes('#main-content'), 'SupportShell must include skip-to-main link');
  assert.ok(shell.includes('aria-label="Support Role Navigation"'), 'SupportShell nav must include accessible aria-label');
  assert.ok(css.includes('.support-skip-link:focus'), 'support-portal.css must reveal skip link on keyboard focus');
});
