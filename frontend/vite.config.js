import { fileURLToPath } from 'node:url';
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const ici = (f) => fileURLToPath(new URL(f, import.meta.url));

// En développement, les adresses /intranet/... renvoient la page de l'application intranet
// (en production, c'est FiltreApplicationWeb qui le fait, avec le contrôle du réseau local).
const intranet = {
  name: 'oliveconnect-intranet',
  configureServer(serveur) {
    serveur.middlewares.use((req, _res, suite) => {
      const chemin = req.url.split('?')[0];
      if ((chemin === '/intranet' || chemin.startsWith('/intranet/')) && !chemin.split('/').pop().includes('.')) {
        req.url = '/intranet.html';
      }
      suite();
    });
  },
};

// Deux applications (artefacts de la 3.1) : olivecollect-web (index.html) et olivecollect-intranet (intranet.html).
// En développement, /api est relayé vers le serveur Open Liberty.
export default defineConfig({
  plugins: [react(), intranet],
  server: {
    port: 5173,
    proxy: { '/api': 'http://localhost:9081' },
  },
  build: {
    outDir: 'dist',
    rollupOptions: {
      input: { web: ici('./index.html'), intranet: ici('./intranet.html') },
    },
  },
  test: {
    environment: 'jsdom',
  },
});
