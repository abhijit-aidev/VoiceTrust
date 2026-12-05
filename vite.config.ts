import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import fs from 'fs';
import path from 'path';
import {defineConfig} from 'vite';

const ORT_DIST_DIR = path.resolve(__dirname, 'node_modules/onnxruntime-web/dist');
const ORT_RUNTIME_FILES = [
  'ort-wasm-simd-threaded.mjs',
  'ort-wasm-simd-threaded.wasm',
  'ort-wasm-simd-threaded.jsep.mjs',
  'ort-wasm-simd-threaded.jsep.wasm',
];

export default defineConfig(() => {
  return {
    optimizeDeps: {
      exclude: ['onnxruntime-web'],
    },
    plugins: [
      react(),
      tailwindcss(),
      // Serves ONNX Runtime Web WASM assets from /ort/* in dev and copies them into dist/ort/* on build
      // so real on-device AASIST inference works offline without external CDNs or committing 30MB+ WASM files.
      {
        name: 'serve-and-copy-ort-wasm',
        configureServer(server) {
          server.middlewares.use('/ort', (req, res, next) => {
            const rawName = (req.url || '/').split('?')[0].replace(/^\/+/, '');
            const safeName = path.basename(rawName);
            if (!safeName.startsWith('ort-wasm')) {
              next();
              return;
            }
            const filePath = path.join(ORT_DIST_DIR, safeName);
            if (!fs.existsSync(filePath)) {
              next();
              return;
            }
            if (safeName.endsWith('.wasm')) {
              res.setHeader('Content-Type', 'application/wasm');
            } else if (safeName.endsWith('.mjs') || safeName.endsWith('.js')) {
              res.setHeader('Content-Type', 'application/javascript; charset=utf-8');
            }
            fs.createReadStream(filePath).pipe(res);
          });
        },
        closeBundle(error?: Error): void {
          if (error) return;
          const distOrtDir = path.resolve(__dirname, 'dist/ort');
          if (!fs.existsSync(ORT_DIST_DIR)) return;
          fs.mkdirSync(distOrtDir, {recursive: true});
          for (const filename of ORT_RUNTIME_FILES) {
            const src = path.join(ORT_DIST_DIR, filename);
            if (fs.existsSync(src)) {
              fs.copyFileSync(src, path.join(distOrtDir, filename));
            }
          }
        },
      },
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
    resolve: {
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
