import test from 'node:test'
import assert from 'node:assert/strict'
import { createPinia } from 'pinia'
import { useLibrary, type Photo } from './library.ts'

const photos: Photo[] = ['a', 'b', 'c', 'd'].map(id => ({
  id, title: id, location: id, alt: id, image: '/' + id, thumbnail: '/thumb/' + id
}))

test('existing saves survive reloads and Saved has its own selection', t => {
  const original = Object.getOwnPropertyDescriptor(globalThis, 'localStorage')
  const storage = new Map([['sesame.saved', '["c","a","d"]']])
  Object.defineProperty(globalThis, 'localStorage', {
    configurable: true,
    value: { getItem: storage.get.bind(storage), setItem: storage.set.bind(storage) }
  })
  t.after(() => {
    if (original) Object.defineProperty(globalThis, 'localStorage', original)
    else Reflect.deleteProperty(globalThis, 'localStorage')
  })

  const library = useLibrary(createPinia())
  library.catalog = photos
  library.select(1)
  library.changeTab(true)
  assert.deepEqual(library.photos.map(p => p.id), ['a', 'c', 'd'])
  library.select(1)
  library.toggleSaved()
  assert.equal(library.current?.id, 'd')
  library.toggleSaved()
  assert.equal(library.current?.id, 'a')
  library.toggleSaved()
  assert.equal(library.current, undefined)
  library.changeTab(false)
  assert.equal(library.index, 1)
  library.toggleSaved()
  assert.equal(storage.get('sesame.saved'), '["b"]')
  const reloaded = useLibrary(createPinia())
  reloaded.catalog = [...photos].reverse()
  reloaded.changeTab(true)
  assert.equal(reloaded.current?.id, 'b')
})

test('a failed request can be retried and an empty catalog is a valid response', async t => {
  const library = useLibrary(createPinia())
  const responses = [new Response(null, { status: 503 }), Response.json({ photos: [] }), Response.json({ photos })]
  t.mock.method(globalThis, 'fetch', async () => responses.shift())
  await library.load()
  assert.equal(library.status, 'error')
  await library.load()
  assert.equal(library.status, 'ready')
  assert.equal(library.photos.length, 0)
  await library.load()
  library.select(-1)
  library.select(photos.length)
  assert.equal(library.current?.id, 'a')
})
