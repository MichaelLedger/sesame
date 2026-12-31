import test from 'node:test'
import assert from 'node:assert/strict'
import { once } from 'node:events'
import { makeServer, startServers } from './server.ts'

test('The local catalog, its assets and the web entry points agree', async t => {
  const app = makeServer()
  t.after(() => { app.close() })
  await new Promise<void>(resolve => app.listen(0, '127.0.0.1', resolve))
  const address = app.address()
  assert(address && typeof address === 'object')
  const get = (path: string, options?: RequestInit) =>
    fetch('http://127.0.0.1:' + address.port + path, options)
  const { photos } = await (await get('/api/photos')).json() as {
    photos: { id: string; image: string; thumbnail: string; title: string; alt: string; location: string }[]
  }
  const ids = new Set(photos.map(p => p.id))
  assert.equal(ids.size, photos.length)
  for (const id of ['moraine', 'white-sands', 'higashiyama', 'beach', 'quiraing']) {
    assert(ids.has(id), 'Missing demo photo or thumbnail: ' + id)
  }
  for (const photo of photos) {
    assert(photo.title && photo.alt && photo.location)
    for (const path of [photo.image, photo.thumbnail]) {
      const response = await get(path)
      assert.equal(response.status, 200)
      assert.equal(response.headers.get('content-type'), 'image/jpeg')
      assert.equal(new DataView(await response.arrayBuffer()).getUint16(0), 0xffd8)
      const etag = response.headers.get('etag')!
      assert.equal((await get(path, { headers: { 'If-None-Match': etag } })).status, 304)
    }
  }
  const html = await (await get('/')).text()
  for (const path of ['/app.js', '/style.css', '/seed.svg']) {
    assert(html.includes('"' + path + '"'), 'Missing web asset ' + path)
    assert.equal((await get(path, { method: 'HEAD' })).status, 200)
  }
  for (const path of ['/server.ts', '/web/App.vue', '/app.ts', '/.git/config', '/photos/catalog.json', '/photos/no.jpg'])
    assert.equal((await get(path)).status, 404)
  assert.equal((await get('/api/photos', { method: 'POST' })).status, 405)
})

test('Mobile mode keeps the website on localhost and shares only the catalog and images', async t => {
  // Use two ephemeral loopback ports so tests never share photos over Wi-Fi.
  const { web, device: server } = startServers(0, '127.0.0.1')
  t.after(() => { web.close(); server?.close() })
  assert(server)
  await Promise.all([once(web, 'listening'), once(server, 'listening')])
  const local = web.address()
  assert(local && typeof local === 'object')
  assert.equal(local.address, '127.0.0.1')
  const homepage = await fetch('http://localhost:' + local.port + '/')
  assert.equal(homepage.status, 200)
  assert.match(await homepage.text(), /src="\/app\.js"/)
  const address = server.address()
  assert(address && typeof address === 'object')
  const get = (path: string) => fetch('http://127.0.0.1:' + address.port + path)
  const { photos } = await (await get('/api/photos')).json()
  for (const path of [photos[0].image, photos[0].thumbnail]) {
    const response = await get(path)
    assert.equal(response.status, 200)
    assert.equal(response.headers.get('content-type'), 'image/jpeg')
    await response.arrayBuffer()
  }
  for (const path of ['/', '/app.js', '/server.ts', '/photos/catalog.json', '/photos/unknown.jpg']) {
    assert.equal((await get(path)).status, 404)
  }
})
