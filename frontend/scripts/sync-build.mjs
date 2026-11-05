import { existsSync, cpSync, copyFileSync, readdirSync, statSync } from 'node:fs';
import { join } from 'node:path';

const distDir = join(process.cwd(), 'dist');
const distAssets = join(distDir, 'assets');
const distIndex = join(distDir, 'index.html');

const frontendAssets = join(process.cwd(), 'assets');
const targetStatic = join(process.cwd(), '..', 'target', 'classes', 'static');

if (existsSync(distAssets)) {
  // Sync to frontend/assets so Maven packaging picks it up
  cpSync(distAssets, frontendAssets, { recursive: true });
}

if (existsSync(targetStatic)) {
  const targetAssets = join(targetStatic, 'assets');
  if (existsSync(targetAssets)) {
    cpSync(distAssets, targetAssets, { recursive: true });
  }

  const targetIndex = join(targetStatic, 'index.html');
  if (existsSync(distIndex)) {
    copyFileSync(distIndex, targetIndex);
  }

  // Update any landing forward targets
  const targetLanding = join(targetStatic, 'landing');
  if (existsSync(targetLanding)) {
    const updateHtmlFiles = (dir) => {
      for (const entry of readdirSync(dir)) {
        const full = join(dir, entry);
        if (statSync(full).isDirectory()) {
          updateHtmlFiles(full);
        } else if (entry.endsWith('.html')) {
          copyFileSync(distIndex, full);
        }
      }
    };
    updateHtmlFiles(targetLanding);
  }
}

