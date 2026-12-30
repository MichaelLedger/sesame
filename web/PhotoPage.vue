<script setup lang="ts">
import { ref } from 'vue'
import type { Photo } from './library'

defineProps<{ photo: Photo }>()
const failed = ref(false)
const attempt = ref(0)

function retry() {
  failed.value = false
  attempt.value++
}
</script>

<template>
  <article>
    <img :key="attempt" :src="photo.image" :alt="photo.alt" loading="lazy"
      draggable="false" @error="failed = true">
    <button v-if="failed" @click="retry">Retry photo</button>
  </article>
</template>
