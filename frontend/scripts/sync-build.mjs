import { existsSync, cpSync, copyFileSync, readdirSync, statSync, unlinkSync, rmSync } from 'node:fs';
import { join } from 'node:path';

const distDir = join(process.cwd(), 'dist');
const distAssets = join(distDir, 'assets');
const distIndex = join(distDir, 'index.html');

const frontendAssets = join(process.cwd(), 'assets');
const targetStatic = join(process.cwd(), '..', 'target', 'classes', 'static');

// Remove obsolete hashed bundles to avoid accumulating duplicate files
if (existsSync(frontendAssets)) {
  for (const file of readdirSync(frontendAssets)) {
    if (file.startsWith('index-') || file.startsWith('favicon-')) {
      unlinkSync(join(frontendAssets, file));
    }
  }
}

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

  const targetDist = join(targetStatic, 'dist');
  if (existsSync(distDir)) {
    cpSync(distDir, targetDist, { recursive: true });
  }

  const staleAuthDirs = ['login', 'register', 'forgot-password', 'reset-password', '2fa', 'device-trust', 'invitation', 'oauth-callback'];
  for (const d of staleAuthDirs) {
    const targetDir = join(targetStatic, 'auth', d);
    if (existsSync(targetDir)) {
      rmSync(targetDir, { recursive: true, force: true });
    }
  }

  for (const appDir of ['onboarding', 'company-admin', 'hiring-manager', 'interviewer', 'recruiter']) {
    const targetAppDir = join(targetStatic, 'app', appDir);
    if (existsSync(targetAppDir)) {
      rmSync(targetAppDir, { recursive: true, force: true });
    }
  }

  for (const f of ['401.html', '404.html', '500.html', 'oauth-callback.html']) {
    const targetFile = join(targetStatic, f);
    if (existsSync(targetFile)) {
      unlinkSync(targetFile);
    }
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

