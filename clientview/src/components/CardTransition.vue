<template>
  <span hidden :data-native-transition="nativeTransition" aria-hidden="true"></span>
</template>

<script setup>
import { onBeforeUnmount, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { installCardNavigation } from '../utils/cardNavigation'

const nativeTransition = typeof document.startViewTransition === 'function'
const router = useRouter()
let dispose
onMounted(() => { dispose = installCardNavigation(router) })
onBeforeUnmount(() => dispose?.())
</script>
