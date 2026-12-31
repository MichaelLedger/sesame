import { watch, type Directive, type Ref } from 'vue'
import { useLibrary } from './library'

// Sample the same grid as Android. Each pixel votes for the higher-contrast foreground.
const columns = 11, rows = 5
const linear = Array.from({ length: 256 }, (_, i) => {
  const c = i / 255
  return c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4
})

function textBounds(element: Element) {
  const range = document.createRange()
  range.selectNodeContents(element)
  return range.getBoundingClientRect()
}

function photoColor(image: HTMLImageElement | null, label: HTMLElement, feed?: HTMLElement) {
  if (!image?.complete || !image.naturalWidth) return 'white'
  // The feed page can still be moving during a swipe. Use its settled viewport.
  const frame = (feed ?? image).getBoundingClientRect()
  if (!frame.width || !frame.height) return 'white'
  const box = label.getBoundingClientRect()
  const text = feed ? textBounds(label.querySelector('h1')!) : textBounds(label)
  const left = feed ? box.left : text.left
  const top = feed ? box.top : text.top
  const width = feed
    ? Math.max(text.right, label.querySelector('#location')!.getBoundingClientRect().right) - left
    : text.width
  const height = feed ? box.height : text.height
  if (width <= 0 || height <= 0) return 'white'

  const canvas = document.createElement('canvas')
  canvas.width = columns
  canvas.height = rows
  const ctx = canvas.getContext('2d')
  if (!ctx) return 'white'
  const scale = getComputedStyle(image).objectFit === 'contain' ? Math.min : Math.max
  const ratio = scale(frame.width / image.naturalWidth, frame.height / image.naturalHeight)
  const w = image.naturalWidth * ratio, h = image.naturalHeight * ratio
  ctx.fillStyle = '#101114'
  ctx.fillRect(0, 0, columns, rows)
  ctx.scale(columns / width, rows / height)
  ctx.translate(frame.left - left, frame.top - top)
  ctx.imageSmoothingEnabled = false
  ctx.drawImage(image, (frame.width - w) / 2, (frame.height - h) / 2, w, h)

  // Match the gradients in body::after and #grid span, including the title padding.
  const shade = ctx.createLinearGradient(0, feed ? 0 : box.top - frame.top, 0, frame.height)
  if (feed) {
    shade.addColorStop(0, '#05081388')
    shade.addColorStop(.24, 'transparent')
    shade.addColorStop(.59, 'transparent')
    shade.addColorStop(.68, '#0306111f')
    shade.addColorStop(1, '#03050ab8')
  } else {
    shade.addColorStop(0, 'transparent')
    shade.addColorStop(1, '#000b')
  }
  ctx.fillStyle = shade
  ctx.fillRect(0, 0, frame.width, frame.height)
  const pixels = ctx.getImageData(0, 0, columns, rows).data
  let light = 0
  for (let i = 0; i < pixels.length; i += 4) {
    const luminance = .2126 * linear[pixels[i]] + .7152 * linear[pixels[i + 1]] + .0722 * linear[pixels[i + 2]]
    if (luminance > .17913) light++
  }
  return light > rows * columns / 2 ? 'black' : 'white'
}

function observeLabel(label: HTMLElement, frame: HTMLElement, index?: number) {
  const page = index === undefined ? frame : frame.children[index]
  function update() {
    const image = page?.querySelector('img')
    try {
      label.style.color = photoColor(image ?? null, label, index === undefined ? undefined : frame)
    } catch (error) {
      // Cross-origin images can be displayed even when the browser blocks pixel reads.
      if (!(error instanceof DOMException) || error.name !== 'SecurityError') throw error
      label.style.color = 'white'
    }
  }
  const observer = new ResizeObserver(update)
  observer.observe(frame)
  observer.observe(label)
  page?.addEventListener('load', update, true)
  return () => {
    page?.removeEventListener('load', update, true)
    observer.disconnect()
  }
}

export function useCaptionContrast(feed: Ref<HTMLElement | null>, caption: Ref<HTMLElement | null>) {
  const library = useLibrary()
  watch([feed, caption, () => library.current, () => library.index, () => library.fit],
    ([viewport, label, , index], _, cleanup) => {
      if (viewport && label) cleanup(observeLabel(label, viewport, index))
    }, { flush: 'post' })
}

const cleanups = new WeakMap<HTMLElement, () => void>()
export const vGalleryTitle: Directive<HTMLElement> = {
  mounted(label) {
    cleanups.set(label, observeLabel(label, label.parentElement!))
  },
  unmounted(label) {
    cleanups.get(label)?.()
    cleanups.delete(label)
  }
}
