import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// "npm run dev": same paths as nginx.conf, with the services on their host ports
const to = (port, path) => ({ target: `http://localhost:${port}`, rewrite: path })

export default defineConfig({
  plugins: [react()],
  // no data: URLs, the Content-Security-Policy in nginx.conf doesn't allow them for fonts
  build: { assetsInlineLimit: 0 },
  server: {
    port: 3000,
    proxy: {
      '^/api/catalog$': to(8082, () => '/stock-service/catalog'),
      '^/api/catalog/[^/]+/stores$': to(8082, (p) => p.replace(/^\/api\/catalog\/([^/]+)\/stores$/, '/stock-service/inventory/product/$1')),
      '^/api/(register|login|me)$': to(8086, (p) => p.replace('/api/', '/customer-service/')),
      '^/api/orders$': {
        target: 'http://localhost:8080',
        rewrite: () => '/order-service/orders',
        configure: (proxy) => proxy.on('proxyReq', (out, req) => {
          if (req.method === 'POST') out.path = '/order-service/create'
        }),
      },
    },
  },
})
