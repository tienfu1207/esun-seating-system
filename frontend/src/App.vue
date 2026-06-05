<script setup>
import SeatingChart from './components/SeatingChart.vue'
</script>

<template>
  <header class="app-header">
    <div class="brand">
      <span class="logo">玉山銀行 E.SUN BANK</span>
      <h1>員工座位安排系統</h1>
    </div>
    <p class="subtitle">人資部門使用 — 顯示各樓層座位、指派與清除座位</p>
  </header>

  <main>
    <SeatingChart />
  </main>
</template>

<style scoped>
.app-header {
  border-bottom: 3px solid var(--esun-green);
  padding-bottom: 16px;
  margin-bottom: 24px;
}
.brand {
  display: flex;
  align-items: baseline;
  gap: 16px;
  flex-wrap: wrap;
}
.logo {
  color: var(--esun-green);
  font-weight: 700;
  font-size: 18px;
}
h1 {
  font-size: 22px;
  margin: 0;
}
.subtitle {
  margin: 8px 0 0;
  color: #57606a;
  font-size: 14px;
}
</style>
