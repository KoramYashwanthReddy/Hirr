import test from 'node:test';
import assert from 'node:assert/strict';
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { spawnSync } from 'node:child_process';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = resolve(dirname(fileURLToPath(import.meta.url)), '../..');
const fixtures = join(root, 'target', 'verification-fixtures');
mkdirSync(fixtures, { recursive: true });

function summarize(name, content, encoding) {
  const log = join(fixtures, name);
  writeFileSync(log, content, encoding);
  const run = spawnSync(process.execPath,
    [join(root, 'scripts', 'testing', 'summarize-node-tests.mjs'), log],
    { cwd: root, encoding: 'utf8' });
  assert.equal(run.status, 0, run.stderr);
  const output = run.stdout.trim().split('; ').at(-1);
  return JSON.parse(readFileSync(output, 'utf8'));
}

test('records completed UTF-8 results and identifies unattributed failures', () => {
  const report = summarize('complete.log', [
    'ℹ tests 4', 'ℹ pass 2', 'ℹ fail 2', 'ℹ skipped 0',
    'test at frontend\\tests\\roles.test.mjs:10:1',
  ].join('\n'), 'utf8');
  assert.equal(report.status, 'COMPLETE');
  assert.equal(report.counts.tests, 4);
  assert.deepEqual(report.failedFiles.map((file) => [file.file, file.failures]), [['roles.test.mjs', 1]]);
  assert.equal(report.unattributedFailures, 1);
});

test('marks a UTF-16 partial run incomplete instead of inventing totals', () => {
  const report = summarize('partial.log', '\uFEFF✔ started\n', 'utf16le');
  assert.equal(report.status, 'INCOMPLETE');
  assert.equal(report.counts, null);
});
