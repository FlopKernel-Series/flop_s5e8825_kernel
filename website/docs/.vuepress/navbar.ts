import { defineNavbarConfig } from 'vuepress-theme-plume'

export const zhNavbar = defineNavbarConfig([
  { text: '首页', link: '/', icon: 'ri:home-2-line' },
  { text: '文档', link: '/guide/intro/', icon: 'ri:book-open-line' },
  { text: '在线修补', link: '/guide/online/', icon: 'ri:tools-line' },
])

export const enNavbar = defineNavbarConfig([
  { text: 'Home', link: '/en/', icon: 'ri:home-2-line' },
  { text: 'Docs', link: '/en/guide/intro/', icon: 'ri:book-open-line' },
  { text: 'Online patch', link: '/en/guide/online/', icon: 'ri:tools-line' },
])
