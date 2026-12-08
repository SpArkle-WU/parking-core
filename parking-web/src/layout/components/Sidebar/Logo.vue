<template>
  <div class="sidebar-logo-container" :class="{'collapse':collapse}" :style="{ backgroundColor: sideTheme === 'theme-dark' && navType !== 3 ? variables.menuBackground : variables.menuLightBackground }">
    <transition name="sidebarLogoFade">
      <router-link v-if="collapse" key="collapse" class="sidebar-logo-link" to="/">
        <img v-if="logo" :src="logo" class="sidebar-logo" />
        <h1 v-else class="sidebar-title" :style="{ color: sideTheme === 'theme-dark' && navType !== 3 ? variables.logoTitleColor : variables.logoLightTitleColor }">{{ title }} </h1>
      </router-link>
      <router-link v-else key="expand" class="sidebar-logo-link" to="/">
        <img v-if="logo" :src="logo" class="sidebar-logo" />
        <div class="sidebar-logo-text">
          <h1 class="sidebar-title" :style="{ color: sideTheme === 'theme-dark' && navType !== 3 ? variables.logoTitleColor : variables.logoLightTitleColor }">{{ title }} </h1>
          <span class="sidebar-logo-sub" v-if="sideTheme === 'theme-dark' && navType !== 3">停车运营管理平台</span>
        </div>
      </router-link>
    </transition>
  </div>
</template>

<script>
import logoImg from '@/assets/logo/logo.png'
import variables from '@/assets/styles/variables.scss'

export default {
  name: 'SidebarLogo',
  props: {
    collapse: {
      type: Boolean,
      required: true
    }
  },
  computed: {
    variables() {
      return variables
    },
    sideTheme() {
      return this.$store.state.settings.sideTheme
    },
    navType() {
      return this.$store.state.settings.navType
    }
  },
  data() {
    return {
      title: process.env.VUE_APP_TITLE,
      logo: logoImg
    }
  }
}
</script>

<style lang="scss" scoped>
.sidebarLogoFade-enter-active {
  transition: opacity 1.5s;
}

.sidebarLogoFade-enter,
.sidebarLogoFade-leave-to {
  opacity: 0;
}

.sidebar-logo-container {
  position: relative;
  height: 56px;
  line-height: 56px;
  background: linear-gradient(135deg, #0e1e3d 0%, #16336b 100%);
  text-align: center;
  overflow: hidden;
  border-bottom: 1px solid rgba(255, 255, 255, .06);

  &::after {
    content: '';
    position: absolute;
    top: -40px;
    right: -40px;
    width: 120px;
    height: 120px;
    background: radial-gradient(circle, rgba(74, 144, 217, .18) 0%, transparent 70%);
    pointer-events: none;
  }

  & .sidebar-logo-link {
    height: 100%;
    width: 100%;
    position: relative;
    z-index: 1;
    display: flex;
    align-items: center;
    justify-content: center;

    & .sidebar-logo {
      width: 30px;
      height: 30px;
      vertical-align: middle;
      margin-right: 10px;
      flex-shrink: 0;
    }

    & .sidebar-logo-text {
      text-align: left;
      line-height: 1.25;
      min-width: 0;

      .sidebar-title {
        display: block;
        margin: 0;
        color: #fff;
        font-weight: 700;
        font-size: 16px;
        letter-spacing: 1px;
        font-family: Avenir, Helvetica Neue, Arial, Helvetica, sans-serif;
      }

      .sidebar-logo-sub {
        display: block;
        margin-top: 3px;
        font-size: 11px;
        letter-spacing: 2px;
        color: rgba(168, 183, 212, .9);
      }
    }
  }

  &.collapse {
    .sidebar-logo {
      margin-right: 0px;
    }

    .sidebar-logo-text {
      display: none;
    }
  }
}
</style>
