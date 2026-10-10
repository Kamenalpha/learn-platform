<template>
  <div ref="layer" class="card-transition" aria-hidden="true" inert></div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { installCardNavigation } from '../utils/cardNavigation'

const layer = ref(null)
const router = useRouter()
let dispose
onMounted(() => { dispose = installCardNavigation(router, layer.value) })
onBeforeUnmount(() => dispose?.())
</script>

<style>
.card-transition { position: fixed; inset: 0; z-index: 2100; pointer-events: none; }
.card-transition-surface {
  position: fixed; top: 0; left: 0; transform-origin: top left; overflow: hidden;
  padding: 28px; border: 1px solid var(--water-line); border-radius: 20px;
  background: linear-gradient(145deg, #e4f2fc, #bfd9ec); color: var(--paper);
  box-shadow: 0 24px 72px rgba(1, 13, 25, .28), inset 0 1px 0 rgba(255,255,255,.7);
  will-change: transform, opacity;
}
.card-transition-title { margin: 0; font-size: 24px; font-weight: 650; }
.card-transition-surface::after {
  content: ''; position: absolute; inset: 0; pointer-events: none;
  background: radial-gradient(ellipse at 0 0, rgba(255,255,255,.3), transparent 65%);
}
</style>
