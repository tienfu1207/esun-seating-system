// ============================================================
// 座位邏輯（純函式，與框架無關，可被 Vitest 完整單元測試）
//
// 狀態模型：
//   working  : 物件，key = 座位序號(字串)，value = { empId, empName }
//              代表「本次操作後期望的座位狀態」。
//   original : 物件，key = 座位序號(字串)，value = empId
//              代表「載入時（已儲存）的座位狀態」，用來判斷是否為本次新異動。
//
// 所有函式皆為純函式：不修改輸入，回傳新的物件，方便測試與配合前端狀態替換。
// ============================================================

/** 依樓層將座位分組並排序（每樓依座位編號、樓層依編號遞增）。 */
export function groupByFloor(seats) {
  const map = new Map()
  for (const s of seats) {
    if (!map.has(s.floorNo)) map.set(s.floorNo, [])
    map.get(s.floorNo).push(s)
  }
  for (const list of map.values()) list.sort((a, b) => a.seatNo - b.seatNo)
  return [...map.entries()]
    .sort((a, b) => a[0] - b[0])
    .map(([floorNo, list]) => ({ floorNo, list }))
}

/** 由後端座位資料建立初始的 working / original 狀態。 */
export function buildInitialState(seats) {
  const working = {}
  const original = {}
  for (const s of seats) {
    if (s.empId) {
      const key = String(s.floorSeatSeq)
      working[key] = { empId: s.empId, empName: s.empName }
      original[key] = s.empId
    }
  }
  return { working, original }
}

/**
 * 判斷座位狀態。
 * @returns {'empty'|'occupied'|'pending'}
 *   empty    空位（灰）
 *   occupied 已儲存的佔用（紅）
 *   pending  本次新指派、尚未儲存（綠）
 */
export function seatStatus(seat, working, original) {
  const key = String(seat.floorSeatSeq)
  const cur = working[key]
  if (!cur) return 'empty'
  if (original[key] && original[key] === cur.empId) return 'occupied'
  return 'pending'
}

/** 取得某座位目前（working 狀態下）的佔用員編，無則回傳 null。 */
export function seatOccupantId(seat, working) {
  const cur = working[String(seat.floorSeatSeq)]
  return cur ? cur.empId : null
}

/**
 * 將員工指派到座位，回傳新的 working。
 * 規則：一位員工只能佔一個座位 → 指派前會先移除其原本所在座位。
 */
export function assignEmployee(working, empId, empName, floorSeatSeq) {
  const next = {}
  // 先複製，並移除該員工原本佔用的任何座位
  for (const k of Object.keys(working)) {
    if (working[k].empId !== empId) next[k] = working[k]
  }
  next[String(floorSeatSeq)] = { empId, empName: empName || '' }
  return next
}

/** 清除座位（將其變回空位），回傳新的 working。 */
export function clearSeat(working, floorSeatSeq) {
  const key = String(floorSeatSeq)
  const next = {}
  for (const k of Object.keys(working)) {
    if (k !== key) next[k] = working[k]
  }
  return next
}

/** 由 working 組成送出後端用的 assignments 陣列。 */
export function buildAssignments(working) {
  return Object.keys(working).map((key) => ({
    empId: working[key].empId,
    floorSeatSeq: Number(key)
  }))
}
