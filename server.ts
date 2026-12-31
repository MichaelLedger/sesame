import { createServer, type RequestListener } from 'node:http'
import { statSync } from 'node:fs'
import { readFile, stat } from 'node:fs/promises'
import { networkInterfaces } from 'node:os'
import { fileURLToPath } from 'node:url'

type Entry = { id: string; title: string; location: string; alt: string }
const file = (path: string) => new URL(path, import.meta.url)
const entries: Entry[] = JSON.parse(await readFile(file('photos/catalog.json'), 'utf8'))
const assets = new Map<string, [string, string]>([
  ['/', ['dist/index.html', 'text/html']],
  ['/app.js', ['dist/app.js', 'text/javascript']],
  ['/style.css', ['dist/style.css', 'text/css']],
  ['/seed.svg', ['dist/seed.svg', 'image/svg+xml']]
])

const ids = new Set<string>()
const photos = entries.flatMap(({ id, title, location, alt }) => {
  const image = '/photos/' + id + '.jpg'
  const thumbnail = '/photos/thumbs/' + id + '.jpg'
  if (!/^[a-z0-9-]+$/.test(id) || ids.has(id) || !title || !location || !alt)
    throw Error('Invalid or duplicate catalog entry: ' + id)
  ids.add(id)

  // Only publish complete pairs from this checkout.
  const paths = [image, thumbnail]
  if (!paths.every(path => statSync(file(path.slice(1)), { throwIfNoEntry: false })?.isFile())) return []
  for (const path of paths) assets.set(path, [path.slice(1), 'image/jpeg'])
  return [{ id, title, location, alt, image, thumbnail }]
})
const feed = JSON.stringify({ photos })

export const serve: RequestListener = async (req, res) => {
  const route = req.url?.split('?')[0] ?? ''
  res.setHeader('X-Content-Type-Options', 'nosniff')
  res.setHeader('Content-Security-Policy', "default-src 'self'; frame-ancestors 'none'; base-uri 'none'")
  if (req.method !== 'GET' && req.method !== 'HEAD') {
    res.writeHead(405, { Allow: 'GET, HEAD' }).end()
    return
  }
  if (route === '/api/photos') {
    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' }).end(feed)
    return
  }
  const asset = assets.get(route)
  if (!asset) {
    res.writeHead(404).end()
    return
  }
  try {
    const [path, type] = asset
    const url = file(path)
    const info = await stat(url)
    const etag = '"' + info.size + '-' + info.mtimeMs + '"'
    res.setHeader('ETag', etag)
    res.setHeader('Cache-Control', type === 'image/jpeg' ? 'private, max-age=3600' : 'no-cache')
    if (req.headers['if-none-match'] === etag) {
      res.writeHead(304).end()
      return
    }
    const data = req.method === 'HEAD' ? undefined : await readFile(url)
    res.writeHead(200, { 'Content-Type': type, 'Content-Length': info.size }).end(data)
  } catch {
    res.writeHead(404).end()
  }
}

export function makeServer(photosOnly = false) {
  if (!photosOnly) return createServer(serve)
  return createServer((req, res) => {
    const route = req.url?.split('?')[0]
    if (route === '/api/photos' || route?.startsWith('/photos/')) return serve(req, res)
    res.writeHead(404).end()
  })
}

function deviceHost(name: string) {
  const host = networkInterfaces()[name]?.find(({ family, internal, address }) =>
    family === 'IPv4' && !internal && /^(10\.|192\.168\.|172\.(1[6-9]|2[0-9]|3[01])\.)/.test(address)
  )
  if (!host) throw Error('No private IPv4 address on ' + name + '. Connect to Wi-Fi or specify the interface with npm run ios:server -- en1 or npm run android:server -- en1.')
  return host.address
}

export function startServers(port: number, deviceAddress?: string) {
  const web = makeServer()
  if (deviceAddress) {
    web.once('error', (error: NodeJS.ErrnoException) => {
      if (error.code !== 'EADDRINUSE') throw error
      console.warn('Local port ' + port + ' is already in use. Keeping the existing local server running.')
    })
  }
  web.listen(port, '127.0.0.1')
  const device = deviceAddress ? makeServer(true).listen(port, deviceAddress) : undefined
  return { web, device }
}

if (process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1]) {
  const port = Number(process.env.PORT || 8787)
  const mobile = process.argv[2] === '--ios' || process.argv[2] === '--android'
  const host = mobile ? deviceHost(process.argv[3] ?? 'en0') : undefined
  const { web, device } = startServers(port, host)
  const localHost = device ? 'localhost' : '127.0.0.1'
  web.once('listening', () => console.log('Sesame on your Mac at http://' + localHost + ':' + port))
  device?.once('listening', () => {
    console.log('iOS Simulator at http://127.0.0.1:' + port)
    console.log('Android Emulator at http://10.0.2.2:' + port)
    console.log('Enter this address in Sesame on your Android device, iPhone or iPad', 'http://' + host + ':' + port)
    console.log('Devices on this network can read the photos. Press Ctrl+C to stop sharing.')
  })
}
