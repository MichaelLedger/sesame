<script setup lang="ts">
import { vGalleryTitle } from './photoContrast'
import { useLibrary } from './library'

defineProps<{ gallery?: boolean }>()
defineEmits<{ jump: [position: number] }>()
const library = useLibrary()
</script>

<template>
  <button v-for="(photo, i) in library.photos" :key="photo.id" :aria-label="photo.title"
    :aria-current="i === library.index ? 'true' : undefined" @click="$emit('jump', i)">
    <img :src="photo.thumbnail" alt="">
    <span v-if="gallery" v-gallery-title>{{ photo.title }}</span>
  </button>
</template>
