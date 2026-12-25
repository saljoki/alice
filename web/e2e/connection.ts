import { type AddressInfo, connect, createServer, type Socket } from 'node:net'
import { test as base } from '@playwright/test'

type Connection = { url: string; cut: () => Promise<void>; restore: () => Promise<void> }

/**
 * For tests with no network: the browser reaches the app through a tunnel that the test can cut. Playwright's own
 * `setOffline` doesn't do: in WebKit it also silences the service worker, which a lost connection doesn't.
 */
export const test = base.extend<{ connection: Connection }>({
  // oxlint-disable-next-line no-empty-pattern
  connection: async ({}, provide, { project }) => {
    const app = new URL(project.use.baseURL!)
    const open = new Set<Socket>()
    const tunnel = createServer((browser) => {
      const server = connect(Number(app.port), app.hostname)
      for (const [end, other] of [[browser, server], [server, browser]] as const) {
        open.add(end)
        end.on('error', () => other.destroy()).on('close', () => open.delete(end))
        end.pipe(other)
      }
    })
    const listen = (port: number) => new Promise<void>((resolve) => tunnel.listen(port, resolve))
    const cut = () =>
      new Promise<void>((resolve) => {
        tunnel.close(() => resolve())
        for (const socket of open) socket.destroy()
      })
    await listen(0)
    const { port } = tunnel.address() as AddressInfo
    await provide({ url: `${app.protocol}//localhost:${port}`, cut, restore: () => listen(port) })
    await cut()
  },
  baseURL: ({ connection }, provide) => provide(connection.url),
})
