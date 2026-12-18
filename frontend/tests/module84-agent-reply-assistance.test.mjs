import test from 'node:test';
import assert from 'node:assert';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { assertSupportModuleReactSurface } from './helpers/support-react-contract.mjs';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT = path.resolve(__dirname, '../../');

test("Module 84 — Agent Reply Assistance, Conversation Summarization & Troubleshooting Recommendations Acceptance Suite (Current Integrity)", () => {
    const manualFiles = fs.readdirSync('src/main/resources/db/manual').filter(x => /^V\d+/.test(x));
    const modFile = manualFiles.find(x => x.startsWith('V293_3__'));
    assert.ok(modFile, 'V293_3 migration must exist');
    assert.ok(fs.readFileSync('src/main/resources/db/manual/' + modFile, 'utf8').includes('CREATE TABLE IF NOT EXISTS'));
    assert.ok(fs.existsSync('src/main/resources/db/migration/V1_57__consolidate_manual_modules_baseline.sql'));
});

