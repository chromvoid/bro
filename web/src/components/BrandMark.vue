<script setup lang="ts">
import { useDocumentVisibility } from '@vueuse/core'
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { listening } from '@/app/voice'
import marks from '@/assets/bro/moods.json'
import { assistantMood, type Mood } from './brandMood'

// An explicit mood keeps the static Bro mark on sign-in and empty states.
defineProps<{ mood?: Mood }>()
const visible = useDocumentVisibility()
const resting = ref(false)
const played = ref(false)
const gesture = computed(() => {
  if (listening.value) return 'listening'
  return played.value ? 'ok' : assistantMood.value
})
let pause: ReturnType<typeof setTimeout> | undefined

function wake() {
  clearTimeout(pause)
  resting.value = false
}

watch(assistantMood, () => {
  played.value = false
  wake()
})
watch([listening, visible], wake)
onBeforeUnmount(() => clearTimeout(pause))

function rest() {
  if (gesture.value === 'listening' || gesture.value === 'thinking') return
  // A result stays in the conversation longer than its one-shot gesture.
  if (gesture.value !== 'ok') played.value = true
  resting.value = true
  pause = setTimeout(wake, 4000 + Math.random() * 5000)
}
</script>

<template>
  <svg
    v-if="mood"
    viewBox="0 0 256 256"
    aria-hidden="true"
    focusable="false"
    data-slot="brand-mark"
    :data-mood="mood"
    class="overflow-hidden rounded-xl"
  >
    <rect class="tile" width="256" height="256" />
    <g class="mark" transform="translate(25.6 25.6) scale(0.8)">
      <path :d="marks.b" fill-rule="evenodd" />
      <g v-if="mood === 'thinking'">
        <path v-for="dot in marks.thinking" :key="dot" :d="dot" />
      </g>
      <path v-else :d="marks[mood]" class="mouth" />
    </g>
  </svg>
  <span
    v-else
    :key="gesture"
    aria-hidden="true"
    data-slot="brand-mark"
    :data-mood="assistantMood"
    :data-gesture="gesture"
    class="avatar"
    :class="{ resting: resting || visible !== 'visible' }"
    @animationend.self="rest"
  />
</template>

<style scoped>
.tile {
  fill: var(--icon-background);
}
.mark {
  fill: var(--icon-foreground);
}
/* Five strips of 36 frames share the same neutral pose at both ends. */
.avatar {
  background: url('@/assets/bro/pushistik.webp') 0 0 / 3600% 500% no-repeat;
}
.avatar[data-gesture='listening'] {
  background-position-y: 25%;
}
.avatar[data-gesture='thinking'] {
  background-position-y: 50%;
}
.avatar[data-gesture='oops'] {
  background-position-y: 75%;
}
.avatar[data-gesture='done'] {
  background-position-y: 100%;
}
@media (prefers-reduced-motion: reduce) {
  .avatar:not([data-gesture='ok']) {
    background-position-x: 40%;
  }
}
@media (prefers-reduced-motion: no-preference) {
  .avatar:not(.resting) {
    animation: play 3s steps(36, jump-none);
  }
  .avatar[data-gesture='thinking']:not(.resting) {
    animation-iteration-count: infinite;
  }
}
@keyframes play {
  from {
    background-position-x: 0;
  }
  to {
    background-position-x: 100%;
  }
}
</style>
