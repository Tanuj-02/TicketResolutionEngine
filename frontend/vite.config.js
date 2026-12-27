import react from '@vitejs/plugin-react'
import tailwindcss from "@tailwindcss/vite"
import { defineConfig } from 'vite'

const incidentTarget = process.env.INCIDENT_PROXY_TARGET || 'http://127.0.0.1:8081'
const ticketTarget = process.env.TICKET_PROXY_TARGET || 'http://127.0.0.1:8080'
export default defineConfig({
  devtools: {
    // Remove this `apply` property to enable devtools for build as well
    apply: 'serve',
  },
  plugins: [react(), tailwindcss()],
  server: {
    proxy: {
      '/api/sla': process.env.SLA_PROXY_TARGET || 'http://127.0.0.1:8083',
      '/api/incidents': incidentTarget,
      '/api/application-services': incidentTarget,
      '/api': ticketTarget,
    },
  },
})
