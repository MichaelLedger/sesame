<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, useTemplateRef } from 'vue'
import { useCaptionContrast } from './photoContrast'
import { useLibrary } from './library'
import { usePhotoNavigation } from './usePhotoNavigation'
import PhotoPage from './PhotoPage.vue'
import PhotoChoices from './PhotoChoices.vue'

const library = useLibrary()
const feed = useTemplateRef<HTMLElement>('feed')
const caption = useTemplateRef<HTMLElement>('caption')
const strip = useTemplateRef<HTMLElement>('strip')
const dialog = useTemplateRef<HTMLDialogElement>('dialog')
const { go, onScroll, openGallery, jump } = usePhotoNavigation(feed, strip, dialog)

useCaptionContrast(feed, caption)

const fullscreen = ref(!!document.fullscreenElement)
const canFullscreen = document.fullscreenEnabled
const fullscreenLabel = computed(() => fullscreen.value ? 'Exit full screen' : 'Full screen')
const pad = (n: number) => String(n).padStart(2, '0')

async function toggleFullscreen() {
  if (document.fullscreenElement) await document.exitFullscreen()
  else await document.documentElement.requestFullscreen()
}

function syncFullscreen() {
  fullscreen.value = !!document.fullscreenElement
}

onMounted(() => {
  document.addEventListener('fullscreenchange', syncFullscreen)
  library.load()
})
onUnmounted(() => document.removeEventListener('fullscreenchange', syncFullscreen))
</script>

<template>
  <main id="feed" ref="feed" aria-label="Photo feed" tabindex="0"
    :class="{ fit: library.fit }" @scroll="onScroll">
    <PhotoPage v-for="photo in library.photos" :key="photo.id" :photo="photo" />
  </main>

  <header>
    <div class="brand"><img alt="" src="/seed.svg">Sesame</div>
    <nav aria-label="Library">
      <button id="discover" :aria-pressed="!library.savedOnly" :disabled="library.status !== 'ready'"
        @click="library.changeTab(false)">Discover</button>
      <button id="saved" :aria-pressed="library.savedOnly" :disabled="library.status !== 'ready'"
        @click="library.changeTab(true)">Saved</button>
    </nav>
    <div class="tools">
      <button class="round" id="gallery" title="Open gallery" aria-label="Open gallery"
        :disabled="!library.current" @click="openGallery">
        <svg viewBox="0 0 24 24"><rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/></svg>
      </button>
      <button v-if="canFullscreen" class="round" id="fullscreen" :aria-label="fullscreenLabel"
        :title="fullscreenLabel" @click="toggleFullscreen">
        <svg viewBox="0 0 24 24"><path d="M4 9V4h5m6 0h5v5m0 6v5h-5m-6 0H4v-5"/></svg>
      </button>
    </div>
  </header>

  <section v-if="!library.current" id="message" role="status">
    <template v-if="library.status === 'loading'">
      <h2>Loading photos…</h2><p></p>
    </template>
    <template v-else-if="library.status === 'error'">
      <h2>Photos unavailable</h2>
      <p>Check the local Sesame server and try again.</p>
      <button @click="library.load()">Retry</button>
    </template>
    <template v-else-if="library.savedOnly">
      <h2>No saved photos</h2>
      <p>Tap the heart on a photo to keep it here.</p>
      <button @click="library.changeTab(false)">Discover photos</button>
    </template>
    <template v-else>
      <h2>No photos yet</h2>
      <p>The local collection is empty.</p>
      <button @click="library.load()">Reload</button>
    </template>
  </section>

  <aside v-else id="controls" aria-label="Browse photos">
    <div class="pager">
      <button class="round" id="prev" aria-label="Previous photo" title="Previous photo"
        :disabled="library.index === 0" @click="go(library.index - 1)">
        <svg viewBox="0 0 24 24"><path d="m6 15 6-6 6 6"/></svg>
      </button>
      <span id="count">{{ pad(library.index + 1) }}<small> / {{ pad(library.photos.length) }}</small></span>
      <button class="round" id="next" aria-label="Next photo" title="Next photo"
        :disabled="library.index === library.photos.length - 1" @click="go(library.index + 1)">
        <svg viewBox="0 0 24 24"><path d="m6 9 6 6 6-6"/></svg>
      </button>
    </div>
    <footer>
      <div ref="caption" class="caption" aria-live="polite" aria-atomic="true">
        <h1>{{ library.current.title }}</h1>
        <div>
          <svg viewBox="0 0 24 24"><path d="M20 10c0 5-8 12-8 12S4 15 4 10a8 8 0 1 1 16 0Z"/><circle cx="12" cy="10" r="2.8"/></svg>
          <span id="location">{{ library.current.location }}</span>
        </div>
      </div>
      <div id="strip" ref="strip" aria-label="Jump to photo" role="group">
        <PhotoChoices @jump="jump" />
      </div>
      <div class="actions">
        <button class="round" id="fit" aria-label="Fit entire photo" :aria-pressed="library.fit"
          :title="library.fit ? 'Fill screen' : 'Fit entire photo'" @click="library.fit = !library.fit">
          <svg viewBox="0 0 24 24"><path d="M3 9h6V3m12 12h-6v6M9 9 3 3m12 12 6 6"/></svg>
        </button>
        <button class="round" id="heart" aria-label="Save photo" :aria-pressed="library.isSaved"
          :title="library.isSaved ? 'Remove from Saved' : 'Save photo'" @click="library.toggleSaved()">
          <svg viewBox="0 0 24 24"><path d="M12 21 3.6 12.5A5.7 5.7 0 0 1 12 4.8a5.7 5.7 0 0 1 8.4 7.7Z"/></svg>
        </button>
      </div>
    </footer>
  </aside>

  <dialog ref="dialog" aria-labelledby="gallery-title" @click.self="dialog?.close()">
    <div class="dialog-heading"><h2 id="gallery-title">Gallery</h2>
      <button id="close" class="round" aria-label="Close gallery" @click="dialog?.close()">
        <svg viewBox="0 0 24 24"><path d="m6 6 12 12M18 6 6 18"/></svg>
      </button>
    </div>
    <div id="grid"><PhotoChoices gallery @jump="jump" /></div>
  </dialog>
</template>
