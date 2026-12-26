import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import fs from 'fs';
import path from 'path';
import {defineConfig} from 'vite';

function turbodmProjectPlugin() {
  const virtualId = 'virtual:turbodm-files';
  const resolvedVirtualId = `\0${virtualId}`;
  const projectRoot = path.resolve(__dirname, 'turbodm-android');

  const collectFiles = (dir: string, base: string): Array<{ path: string; content: string; size: number }> => {
    const entries = fs.readdirSync(dir, { withFileTypes: true });
    const results: Array<{ path: string; content: string; size: number }> = [];
    for (const entry of entries) {
      const fullPath = path.join(dir, entry.name);
      const relPath = path.posix.join(base, entry.name);
      if (entry.isDirectory()) {
        if (entry.name === 'build' || entry.name === '.gradle') continue;
        results.push(...collectFiles(fullPath, relPath));
      } else {
        const content = fs.readFileSync(fullPath, 'utf-8');
        results.push({ path: relPath, content, size: Buffer.byteLength(content, 'utf-8') });
      }
    }
    return results.sort((a, b) => a.path.localeCompare(b.path));
  };

  return {
    name: 'turbodm-project-files',
    resolveId(id: string) {
      if (id === virtualId) return resolvedVirtualId;
    },
    load(id: string) {
      if (id === resolvedVirtualId) {
        const files = fs.existsSync(projectRoot) ? collectFiles(projectRoot, '') : [];
        return `export const TURBODM_FILES = ${JSON.stringify(files)};`;
      }
    },
  };
}

export default defineConfig(() => {
  return {
    plugins: [
      react(),
      tailwindcss(),
      turbodmProjectPlugin(),
      // Copies src/assets into dist/ so root-relative URLs like
      // "/src/assets/images/..." (e.g. generate_image output) still resolve
      // in production builds. Do not remove.
      {
        name: 'copy-unbundled-src-assets',
        apply: 'build',
        closeBundle(error?: Error): void {
          if (error) {
            return;
          }
          const distDir = path.resolve(__dirname, 'dist');
          const srcAssets = path.resolve(__dirname, 'src/assets');
          const distAssets = path.resolve(distDir, 'src/assets');
          if (fs.existsSync(distDir) && fs.existsSync(srcAssets)) {
            fs.cpSync(srcAssets, distAssets, {recursive: true, force: true});
          }
        },
      },
    ],
    // Pre-bundle pre-installed React hook libraries at boot so lazy discovery
    // with HMR disabled cannot split React across mismatched .vite/deps hashes.
    optimizeDeps: {
      include: ['react', 'react-dom', 'react-dom/client', 'lucide-react'],
    },
    resolve: {
      dedupe: ['react', 'react-dom'],
      alias: {
        '@': path.resolve(__dirname, '.'),
      },
    },
    server: {
      // HMR is disabled in AI Studio via DISABLE_HMR env var.
      // Do not modify—file watching is disabled to prevent flickering during agent edits.
      hmr: process.env.DISABLE_HMR !== 'true',
      // Disable file watching when DISABLE_HMR is true to save CPU during agent edits.
      watch: process.env.DISABLE_HMR === 'true' ? null : {},
    },
  };
});
