import { onMounted, onUnmounted, watch, type Ref } from 'vue'
import { useLibrary } from './library'

export function usePhotoNavigation(
  feed: Ref<HTMLElement | null>,
  strip: Ref<HTMLElement | null>,
  dialog: Ref<HTMLDialogElement | null>
) {
  const library = useLibrary()

  function centerThumbnail() {
    const row = strip.value
    const thumb = row?.children[library.index]
    if (!row || !thumb) return
    row.scrollLeft += thumb.getBoundingClientRect().left - row.getBoundingClientRect().left
      - (row.clientWidth - thumb.clientWidth) / 2
  }

  function go(position: number, animate = true) {
    const list = feed.value
    if (!list || !library.photos[position]) return
    const smooth = animate && !matchMedia('(prefers-reduced-motion: reduce)').matches
    list.scrollTo({ top: position * list.clientHeight, behavior: smooth ? 'smooth' : 'auto' })
    if (!smooth) {
      library.select(position)
      centerThumbnail()
    }
  }

  function onScroll() {
    const list = feed.value
    if (!list?.clientHeight) return
    library.select(Math.round(list.scrollTop / list.clientHeight))
  }

  function openGallery() {
    dialog.value?.showModal()
    dialog.value?.querySelector('[aria-current]')?.scrollIntoView({ block: 'center' })
  }

  function jump(position: number) {
    if (dialog.value?.open) dialog.value.close()
    go(position, false)
  }

  function onKey(event: KeyboardEvent) {
    if (dialog.value?.open || event.altKey || event.metaKey || event.ctrlKey) return
    const keys: Record<string, number> = {
      ArrowUp: library.index - 1, ArrowDown: library.index + 1,
      PageUp: library.index - 1, PageDown: library.index + 1,
      Home: 0, End: library.photos.length - 1
    }
    if (!Object.hasOwn(keys, event.key)) return
    event.preventDefault()
    go(keys[event.key])
  }

  // Align after Vue has patched the pages for a tab change or removal.
  const align = () => go(library.index, false)
  watch(() => library.photos, align, { flush: 'post' })
  watch(() => library.index, centerThumbnail, { flush: 'post' })

  const observer = new ResizeObserver(align)
  onMounted(() => {
    if (feed.value) observer.observe(feed.value)
    document.addEventListener('keydown', onKey)
  })
  onUnmounted(() => {
    observer.disconnect()
    document.removeEventListener('keydown', onKey)
  })

  return { go, onScroll, openGallery, jump }
}
