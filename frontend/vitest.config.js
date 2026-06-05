import { defineConfig } from 'vitest/config'

// 前端單元測試設定。預設於 node 環境執行純邏輯測試（快速、無需瀏覽器）。
export default defineConfig({
  test: {
    environment: 'node',
    include: ['src/**/*.test.js'],
    coverage: {
      provider: 'v8',
      include: ['src/lib/**/*.js'],
      reporter: ['text', 'html']
    }
  }
})
