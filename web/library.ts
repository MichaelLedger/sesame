import { computed, ref, shallowRef } from 'vue'
import { defineStore } from 'pinia'

export type Photo = {
  id: string
  title: string
  location: string
  alt: string
  image: string
  thumbnail: string
}

const storageKey = 'sesame.saved'

function readSaved() {
  try {
    const ids: unknown = JSON.parse(localStorage.getItem(storageKey) ?? '[]')
    if (Array.isArray(ids)) return new Set<string>(ids.filter(id => typeof id === 'string'))
  } catch { /* Fall back to session-only favorites when storage is unavailable. */ }
  return new Set<string>()
}

export const useLibrary = defineStore('library', () => {
  const catalog = shallowRef<Photo[]>([])
  const status = ref<'loading' | 'ready' | 'error'>('loading')
  const saved = ref(readSaved())
  const savedOnly = ref(false)
  const fit = ref(false)
  const discoveryId = ref('')
  const index = ref(0)

  const photos = computed(() => savedOnly.value
    ? catalog.value.filter(photo => saved.value.has(photo.id))
    : catalog.value)
  const current = computed<Photo | undefined>(() => photos.value[index.value])
  const isSaved = computed(() => !!current.value && saved.value.has(current.value.id))

  function select(position: number) {
    const photo = photos.value[position]
    if (!photo) return
    index.value = position
    if (!savedOnly.value) discoveryId.value = photo.id
  }

  function changeTab(showSaved: boolean) {
    if (showSaved === savedOnly.value) return
    savedOnly.value = showSaved
    const previous = showSaved ? 0 : catalog.value.findIndex(p => p.id === discoveryId.value)
    index.value = Math.max(0, previous)
  }

  function toggleSaved() {
    const photo = current.value
    if (!photo) return
    if (saved.value.has(photo.id)) saved.value.delete(photo.id)
    else saved.value.add(photo.id)
    if (savedOnly.value) {
      // Keep the next photo in place or step back after removing the last one.
      index.value = Math.max(0, Math.min(index.value, photos.value.length - 1))
    }
    try {
      localStorage.setItem(storageKey, JSON.stringify([...saved.value]))
    } catch { /* Keep the in-memory selection even if storage is full. */ }
  }

  async function load() {
    status.value = 'loading'
    try {
      const response = await fetch('/api/photos', { signal: AbortSignal.timeout(10000) })
      if (!response.ok) throw Error('Photo service unavailable')
      const data = await response.json()
      if (!Array.isArray(data.photos)) throw Error('Invalid photo catalog')
      catalog.value = data.photos
      select(0)
      status.value = 'ready'
    } catch {
      status.value = 'error'
    }
  }

  return {
    catalog, status, saved, savedOnly, fit, discoveryId, index, photos, current, isSaved,
    select, changeTab, toggleSaved, load
  }
})
