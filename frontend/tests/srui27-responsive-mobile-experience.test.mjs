// SRUI-27: Responsive Mobile Experience (Support Portal CSS & React Shell)
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { SUPPORT_ROLES_ROOT } from './helpers/support-react-contract.mjs';

test('SRUI-27: Support Portal CSS & Shell Enforce Responsive Layouts', () => {
  const css = fs.readFileSync(path.join(SUPPORT_ROLES_ROOT, 'common', 'styles', 'support-portal.css'), 'utf8');
  assert.ok(css.includes('flex-wrap: wrap') || css.includes('@media'), 'support-portal.css must support responsive wrapping/breakpoints');
  const kpi = fs.readFileSync(path.join(SUPPORT_ROLES_ROOT, 'common', 'components', 'SupportKpiGrid.tsx'), 'utf8');
  assert.ok(kpi.includes('grid') || css.includes('grid-template-columns'), 'KPI grid must use responsive grid layout');
});
