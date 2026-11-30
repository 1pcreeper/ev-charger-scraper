import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'
import { VitePWA } from 'vite-plugin-pwa'

export default defineConfig({
  plugins: [
    tailwindcss(),
    react(),
    VitePWA({
      registerType: 'autoUpdate',
      manifest: {
        name: 'EV-Boy Data Collector',
        short_name: 'EV-Boy',
        description: '3D Heatmap for EV Charger Data',
        theme_color: '#ffffff',
        icons: []
      }
    })
  ],
})
