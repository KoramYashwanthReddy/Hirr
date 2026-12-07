import { readFileSync, mkdirSync, writeFileSync } from 'node:fs';
import { basename, join, resolve } from 'node:path';

const input = process.argv[2];
if (!input) {
  console.error('Usage: node scripts/testing/summarize-node-tests.mjs <completed-node-test-log>');
  process.exit(2);
}

const raw = readFileSync(resolve(input));
const log = (raw[0] === 0xff && raw[1] === 0xfe
  ? raw.toString('utf16le')
  : raw.toString('utf8')).replace(/^\uFEFF/, '');
const counts = Object.fromEntries(
  [...log.matchAll(/^(?:ℹ|#)\s+(tests|pass|fail|skipped|cancelled)\s+(\d+)\s*$/gm)]
    .map((match) => [match[1], Number(match[2])]),
);
const complete = ['tests', 'pass', 'fail', 'skipped'].every((key) => Number.isInteger(counts[key]))
  && counts.pass + counts.fail + counts.skipped === counts.tests;

const failedFiles = new Map();
for (const match of log.matchAll(/^test at (.+?\.test\.mjs):\d+:\d+\s*$/gm)) {
  const file = basename(match[1].replaceAll('\\', '/'));
  failedFiles.set(file, (failedFiles.get(file) ?? 0) + 1);
}

const result = {
  schemaVersion: 1,
  recordedAt: new Date().toISOString(),
  sourceLog: basename(input),
  status: complete ? 'COMPLETE' : 'INCOMPLETE',
  counts: complete ? counts : null,
  failedFiles: [...failedFiles].map(([file, failures]) => ({ file, failures }))
    .sort((a, b) => b.failures - a.failures || a.file.localeCompare(b.file)),
  unattributedFailures: complete
    ? Math.max(0, counts.fail - [...failedFiles.values()].reduce((total, value) => total + value, 0))
    : null,
};
const outputDir = resolve('target', 'verification-results');
mkdirSync(outputDir, { recursive: true });
const output = join(outputDir, `frontend-${result.recordedAt.replaceAll(':', '-')}.json`);
writeFileSync(output, `${JSON.stringify(result, null, 2)}\n`);
console.log(`${result.status}: ${complete ? `${counts.pass} passed, ${counts.fail} failed, ${counts.skipped} skipped` : 'summary unavailable'}; ${output}`);
