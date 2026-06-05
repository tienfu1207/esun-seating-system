<script setup>
import { ref, computed, onMounted } from 'vue'
import { fetchSeats, fetchEmployees, saveSeating } from '../api/seating.js'
import {
  groupByFloor,
  buildInitialState,
  seatStatus as calcSeatStatus,
  seatOccupantId as calcOccupantId,
  assignEmployee,
  clearSeat,
  buildAssignments
} from '../lib/seatLogic.js'

const seats = ref([])         // 後端回傳的座位（含樓層 / 座位編號 / 佔用者）
const employees = ref([])     // 員工下拉清單
const selectedEmpId = ref('')

// working / original 為純物件（以 ref 整包替換，配合純函式狀態管理）
const working = ref({})       // 本次操作後「期望的座位狀態」
const original = ref({})      // 載入時的原始佔用狀態（判斷是否為本次新異動）

const loading = ref(false)
const saving = ref(false)
const message = ref('')
const messageType = ref('info') // info | error | success

// 依樓層分組，方便畫面以「每樓一列」呈現
const floors = computed(() => groupByFloor(seats.value))

const empNameMap = computed(() => {
  const m = {}
  for (const e of employees.value) m[e.empId] = e.name
  return m
})

function notify(text, type = 'info') {
  message.value = text
  messageType.value = type
}

async function load() {
  loading.value = true
  notify('')
  try {
    const [seatData, empData] = await Promise.all([fetchSeats(), fetchEmployees()])
    seats.value = seatData
    employees.value = empData
    const init = buildInitialState(seatData)
    working.value = init.working
    original.value = init.original
  } catch (err) {
    notify('載入失敗：' + err.message, 'error')
  } finally {
    loading.value = false
  }
}

function seatStatus(seat) {
  return calcSeatStatus(seat, working.value, original.value)
}

function seatOccupantId(seat) {
  return calcOccupantId(seat, working.value)
}

function onSeatClick(seat) {
  const occupant = calcOccupantId(seat, working.value)

  if (occupant) {
    // 已佔用 → 清除為空位
    working.value = clearSeat(working.value, seat.floorSeatSeq)
    notify(`已清除 ${seat.floorNo}樓 座位${seat.seatNo}`, 'info')
    return
  }

  // 空位 → 需先選擇員工
  if (!selectedEmpId.value) {
    notify('請先從下拉選單選擇員工', 'error')
    return
  }

  working.value = assignEmployee(
    working.value,
    selectedEmpId.value,
    empNameMap.value[selectedEmpId.value],
    seat.floorSeatSeq
  )
  notify(`已將員編 ${selectedEmpId.value} 指派至 ${seat.floorNo}樓 座位${seat.seatNo}`, 'info')
}

async function onSubmit() {
  saving.value = true
  notify('')
  try {
    await saveSeating(buildAssignments(working.value))
    notify('座位安排已成功儲存', 'success')
    await load() // 重新載入，使狀態回到已儲存（綠→紅）
  } catch (err) {
    notify('儲存失敗：' + err.message, 'error')
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <section class="toolbar">
    <label class="field">
      選擇員工：
      <select v-model="selectedEmpId">
        <option value="">-- 請選擇員工 --</option>
        <option v-for="e in employees" :key="e.empId" :value="e.empId">
          {{ e.empId }} - {{ e.name }}
        </option>
      </select>
    </label>
    <span class="hint">選好員工後，點選空座位即可指派；點選已佔用座位則清除。</span>
  </section>

  <p v-if="message" :class="['message', messageType]">{{ message }}</p>

  <div v-if="loading" class="loading">載入中…</div>

  <div v-else class="grid">
    <div v-for="floor in floors" :key="floor.floorNo" class="floor-row">
      <button
        v-for="seat in floor.list"
        :key="seat.floorSeatSeq"
        type="button"
        :class="['seat', seatStatus(seat)]"
        @click="onSeatClick(seat)"
      >
        <span class="seat-label">{{ floor.floorNo }}樓: 座位{{ seat.seatNo }}</span>
        <span v-if="seatOccupantId(seat)" class="seat-emp">[員編:{{ seatOccupantId(seat) }}]</span>
      </button>
    </div>
  </div>

  <div class="legend">
    <span class="legend-item"><i class="box empty"></i>空位</span>
    <span class="legend-item"><i class="box occupied"></i>已佔用</span>
    <span class="legend-item"><i class="box pending"></i>請選擇（本次新指派）</span>
  </div>

  <button class="submit-btn" type="button" :disabled="saving || loading" @click="onSubmit">
    {{ saving ? '儲存中…' : '送出' }}
  </button>
</template>

<style scoped>
.toolbar {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}
.field {
  font-size: 14px;
  font-weight: 600;
}
select {
  margin-left: 8px;
  padding: 8px 10px;
  font-size: 14px;
  border: 1px solid var(--color-border);
  border-radius: 6px;
  min-width: 200px;
}
.hint {
  font-size: 13px;
  color: #57606a;
}
.message {
  padding: 10px 14px;
  border-radius: 6px;
  font-size: 14px;
  margin: 0 0 16px;
}
.message.info { background: #eef4ff; color: #0b5cad; }
.message.error { background: #fdecea; color: #b3261e; }
.message.success { background: #e7f6ec; color: var(--esun-green-dark); }
.loading { padding: 24px; color: #57606a; }

.grid {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.floor-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
}
.seat {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  min-height: 64px;
  padding: 10px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  cursor: pointer;
  font-size: 14px;
  font-weight: 600;
  transition: filter 0.12s ease;
}
.seat:hover { filter: brightness(0.96); }
.seat.empty { background: var(--color-empty); color: #1f2328; }
.seat.occupied { background: var(--color-occupied); color: #fff; border-color: var(--color-occupied); }
.seat.pending { background: var(--color-pending); color: #14532d; border-color: #57c957; }
.seat-emp { font-size: 13px; font-weight: 700; }

.legend {
  display: flex;
  gap: 20px;
  margin: 20px 0;
  font-size: 14px;
}
.legend-item { display: inline-flex; align-items: center; gap: 8px; }
.box {
  width: 22px;
  height: 16px;
  border-radius: 3px;
  border: 1px solid var(--color-border);
  display: inline-block;
}
.box.empty { background: var(--color-empty); }
.box.occupied { background: var(--color-occupied); border-color: var(--color-occupied); }
.box.pending { background: var(--color-pending); border-color: #57c957; }

.submit-btn {
  background: #1f6feb;
  color: #fff;
  border: none;
  border-radius: 6px;
  padding: 10px 28px;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
}
.submit-btn:hover { background: #1a5fce; }
.submit-btn:disabled { background: #9db7e0; cursor: not-allowed; }
</style>
