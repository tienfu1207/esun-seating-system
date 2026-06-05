import { describe, it, expect } from 'vitest'
import {
  groupByFloor,
  buildInitialState,
  seatStatus,
  seatOccupantId,
  assignEmployee,
  clearSeat,
  buildAssignments
} from './seatLogic.js'

const seats = [
  { floorSeatSeq: 1, floorNo: 1, seatNo: 1, empId: null, empName: null },
  { floorSeatSeq: 3, floorNo: 1, seatNo: 3, empId: '12006', empName: '王小明' },
  { floorSeatSeq: 7, floorNo: 2, seatNo: 3, empId: '16142', empName: '李美華' },
  { floorSeatSeq: 5, floorNo: 2, seatNo: 1, empId: null, empName: null }
]

describe('groupByFloor', () => {
  it('依樓層遞增分組', () => {
    expect(groupByFloor(seats).map((f) => f.floorNo)).toEqual([1, 2])
  })

  it('每樓內依座位編號排序', () => {
    const floors = groupByFloor(seats)
    expect(floors[1].list.map((s) => s.seatNo)).toEqual([1, 3])
  })
})

describe('buildInitialState', () => {
  it('只收錄有員工的座位', () => {
    const { working, original } = buildInitialState(seats)
    expect(Object.keys(working).sort()).toEqual(['3', '7'])
    expect(original['3']).toBe('12006')
  })
})

describe('seatStatus', () => {
  const { working, original } = buildInitialState(seats)

  it('空位 → empty', () => {
    expect(seatStatus({ floorSeatSeq: 1 }, working, original)).toBe('empty')
  })

  it('已儲存的佔用 → occupied', () => {
    expect(seatStatus({ floorSeatSeq: 3 }, working, original)).toBe('occupied')
  })

  it('本次新指派 → pending', () => {
    const w = assignEmployee(working, '10001', '吳建宏', 1)
    expect(seatStatus({ floorSeatSeq: 1 }, w, original)).toBe('pending')
  })
})

describe('assignEmployee', () => {
  const { working } = buildInitialState(seats)

  it('指派後可取得佔用員編', () => {
    const w = assignEmployee(working, '10001', '吳建宏', 1)
    expect(seatOccupantId({ floorSeatSeq: 1 }, w)).toBe('10001')
  })

  it('一位員工只能佔一個座位：換位時釋放舊座位', () => {
    const w = assignEmployee(working, '12006', '王小明', 2)
    expect(seatOccupantId({ floorSeatSeq: 2 }, w)).toBe('12006')
    expect(seatOccupantId({ floorSeatSeq: 3 }, w)).toBeNull()
  })

  it('為純函式：不修改輸入', () => {
    assignEmployee(working, '12006', '王小明', 2)
    expect(seatOccupantId({ floorSeatSeq: 3 }, working)).toBe('12006')
  })
})

describe('clearSeat', () => {
  const { working } = buildInitialState(seats)

  it('清除座位後變空位', () => {
    const w = clearSeat(working, 3)
    expect(seatOccupantId({ floorSeatSeq: 3 }, w)).toBeNull()
  })

  it('不修改輸入', () => {
    clearSeat(working, 3)
    expect(Object.keys(working)).toContain('3')
  })
})

describe('buildAssignments', () => {
  it('組成正確結構且座位序號為數字', () => {
    const { working } = buildInitialState(seats)
    const result = buildAssignments(working).sort((a, b) => a.floorSeatSeq - b.floorSeatSeq)
    expect(result).toEqual([
      { empId: '12006', floorSeatSeq: 3 },
      { empId: '16142', floorSeatSeq: 7 }
    ])
  })

  it('空狀態回傳空陣列', () => {
    expect(buildAssignments({})).toEqual([])
  })
})
