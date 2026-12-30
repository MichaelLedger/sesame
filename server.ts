import { createServer, type RequestListener } from 'node:http'
import { statSync } from 'node:fs'
import { readFile, stat } from 'node:fs/promises'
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

export function makeServer() {
  return createServer(serve)
}

if (process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1]) {
  const port = Number(process.env.PORT || 8787)
  makeServer().listen(port, '127.0.0.1', () => console.log('Sesame is ready at http://127.0.0.1:' + port))
}
