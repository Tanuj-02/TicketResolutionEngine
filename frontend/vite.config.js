import react from '@vitejs/plugin-react'
import tailwindcss from "@tailwindcss/vite"
import { defineConfig, loadEnv } from 'vite'
import process from 'node:process'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const target = (name, fallback) => process.env[name] || env[name] || fallback
  const ticketTarget = target('TICKET_PROXY_TARGET', 'http://127.0.0.1:8080')
  const incidentTarget = target('INCIDENT_PROXY_TARGET', 'http://127.0.0.1:8081')
  const routingTarget = target('ROUTING_PROXY_TARGET', 'http://127.0.0.1:8082')
  const slaTarget = target('SLA_PROXY_TARGET', 'http://127.0.0.1:8083')

  return {
    devtools: {
      // Remove this `apply` property to enable devtools for build as well
      apply: 'serve',
    },
    plugins: [react(), tailwindcss()],
    server: {
      proxy: {
        '/api/sla': slaTarget,
        '/api/admin/sla-policies': slaTarget,
        '/api/incidents': incidentTarget,
        '/api/application-services': incidentTarget,
        '/api/routing': routingTarget,
        '/api': ticketTarget,
      },
    },
  }
})
