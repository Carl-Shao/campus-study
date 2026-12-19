<script setup lang="ts">
import { lightTheme, dateZhCN, zhCN } from 'naive-ui'
import { themeOverrides } from '@/theme/naive'
</script>

<template>
  <n-config-provider :theme="lightTheme" :theme-overrides="themeOverrides" :locale="zhCN" :date-locale="dateZhCN" abstract>
    <router-view />
  </n-config-provider>
</template>
