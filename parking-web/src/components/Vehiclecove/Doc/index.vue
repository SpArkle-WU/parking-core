<template>
  <div>
    <svg-icon icon-class="question" @click="goto" />
  </div>
</template>

<script>
export default {
  name: 'VehiclecoveDoc',
  data() {
    return {
      url: 'http://doc.vehiclecove.vip/vehiclecove-vue'
    }
  },
  methods: {
    goto() {
      window.open(this.url)
    }
  }
}
</script>
