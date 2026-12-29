type Photo = {
  id: string
  title: string
  location: string
  alt: string
  image: string
  thumbnail: string
}

const el = <T extends HTMLElement = HTMLElement>(selector: string) => document.querySelector<T>(selector)!
const button = (id: string) => el<HTMLButtonElement>('#' + id)
const feed = el('#feed')
const strip = el('#strip')
const dialog = el<HTMLDialogElement>('dialog')
const grid = el('#grid')
const message = el('#message')
const storageKey = 'sesame.saved'
let all: Photo[] = []
let photos: Photo[] = []
let savedOnly = false
let index = 0
let lastDiscovery = ''
let saved = new Set<string>()
try {
  saved = new Set(JSON.parse(localStorage.getItem(storageKey) || '[]'))
} catch { /* Storage may be disabled in a private browser. */ }

function photoButton(photo: Photo, i: number, gallery: boolean) {
  const item = document.createElement('button')
  const image = new Image()
  image.src = photo.thumbnail
  image.alt = ''
  item.setAttribute('aria-label', photo.title)
  item.append(image)
  if (gallery) {
    const title = document.createElement('span')
    title.textContent = photo.title
    item.append(title)
  }
  item.onclick = () => {
    if (gallery) dialog.close()
    go(i, false)
  }
  return item
}

function page(photo: Photo) {
  const article = document.createElement('article')
  const image = new Image()
  image.alt = photo.alt
  image.loading = 'lazy'
  image.draggable = false
  image.onerror = () => {
    const retry = document.createElement('button')
    retry.textContent = 'Retry photo'
    retry.onclick = () => {
      retry.remove()
      image.src = photo.image
    }
    article.append(retry)
  }
  image.src = photo.image
  article.append(image)
  return article
}

function select(i: number) {
  index = i
  const current = photos[i]
  if (!current) return
  if (!savedOnly) lastDiscovery = current.id
  el('h1').textContent = current.title
  el('#location').textContent = current.location
  const pad = (n: number) => String(n).padStart(2, '0')
  const total = document.createElement('small')
  total.textContent = ' / ' + pad(photos.length)
  el('#count').replaceChildren(pad(i + 1), total)
  button('prev').disabled = i === 0
  button('next').disabled = i === photos.length - 1
  const active = saved.has(current.id)
  button('heart').setAttribute('aria-pressed', String(active))
  button('heart').title = active ? 'Remove from Saved' : 'Save photo'
  for (const container of [strip, grid]) {
    container.querySelector('[aria-current]')?.removeAttribute('aria-current')
    container.children[i].setAttribute('aria-current', 'true')
  }
  const thumb = strip.children[i] as HTMLElement
  strip.scrollLeft += thumb.getBoundingClientRect().left - strip.getBoundingClientRect().left
    - (strip.clientWidth - thumb.offsetWidth) / 2
}

function go(i: number, animate = true) {
  if (!photos[i]) return
  const smooth = animate && !matchMedia('(prefers-reduced-motion: reduce)').matches
  feed.scrollTo({ top: i * feed.clientHeight, behavior: smooth ? 'smooth' : 'auto' })
  if (!smooth) select(i)
}

function notice(title: string, body: string, action: string, run: () => void) {
  el('#message h2').textContent = title
  el('#message p').textContent = body
  const control = el<HTMLButtonElement>('#message button')
  control.textContent = action
  control.hidden = !action
  control.onclick = run
  message.hidden = false
}

function render(start: number) {
  photos = savedOnly ? all.filter(photo => saved.has(photo.id)) : all
  button('saved').setAttribute('aria-pressed', String(savedOnly))
  button('discover').setAttribute('aria-pressed', String(!savedOnly))
  button('gallery').disabled = !photos.length
  el('#controls').hidden = !photos.length
  message.hidden = true
  feed.replaceChildren(...photos.map(page))
  strip.replaceChildren(...photos.map((photo, i) => photoButton(photo, i, false)))
  grid.replaceChildren(...photos.map((photo, i) => photoButton(photo, i, true)))
  if (photos.length) go(Math.max(0, Math.min(start, photos.length - 1)), false)
  else if (savedOnly) notice('No saved photos', 'Tap the heart on a photo to keep it here.', 'Discover photos', () => changeTab(false))
  else notice('No photos yet', 'The local collection is empty.', 'Reload', load)
}

function changeTab(value: boolean) {
  if (value === savedOnly) return
  savedOnly = value
  render(value ? 0 : all.findIndex(p => p.id === lastDiscovery))
}

button('discover').onclick = () => changeTab(false)
button('saved').onclick = () => changeTab(true)
button('next').onclick = () => go(index + 1)
button('prev').onclick = () => go(index - 1)
button('heart').onclick = () => {
  const id = photos[index].id
  if (saved.has(id)) saved.delete(id)
  else saved.add(id)
  try { localStorage.setItem(storageKey, JSON.stringify([...saved])) } catch { /* Session only. */ }
  if (savedOnly) render(index)
  else select(index)
}
button('fit').onclick = () => {
  const fit = feed.classList.toggle('fit')
  button('fit').setAttribute('aria-pressed', String(fit))
  button('fit').title = fit ? 'Fill screen' : 'Fit entire photo'
}
button('gallery').onclick = () => {
  dialog.showModal()
  grid.querySelector('[aria-current]')?.scrollIntoView({block: 'center'})
}
button('close').onclick = () => dialog.close()
dialog.onclick = e => { if (e.target === dialog) dialog.close() }
button('fullscreen').hidden = !document.fullscreenEnabled
button('fullscreen').onclick = async () => {
  if (document.fullscreenElement) await document.exitFullscreen()
  else await document.documentElement.requestFullscreen()
}
document.onfullscreenchange = () => {
  const label = document.fullscreenElement ? 'Exit full screen' : 'Full screen'
  button('fullscreen').title = label
  button('fullscreen').setAttribute('aria-label', label)
}
feed.onscroll = () => {
  const next = Math.round(feed.scrollTop / feed.clientHeight)
  if (next !== index && photos[next]) select(next)
}
new ResizeObserver(() => go(index, false)).observe(feed)
document.onkeydown = event => {
  if (dialog.open || event.altKey || event.metaKey || event.ctrlKey) return
  const keys: Record<string, number> = {
    ArrowUp: index - 1, ArrowDown: index + 1, PageUp: index - 1,
    PageDown: index + 1, Home: 0, End: photos.length - 1
  }
  if (Object.hasOwn(keys, event.key)) {
    event.preventDefault()
    go(keys[event.key])
  }
}

async function load() {
  for (const id of ['gallery', 'discover', 'saved']) button(id).disabled = true
  notice('Loading photos…', '', '', load)
  try {
    const response = await fetch('/api/photos', {signal: AbortSignal.timeout(10000)})
    if (!response.ok) throw Error()
    all = (await response.json()).photos
    render(0)
    button('discover').disabled = button('saved').disabled = false
  } catch {
    notice('Photos unavailable', 'Check the local Sesame server and try again.', 'Retry', load)
  }
}
load()
