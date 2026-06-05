// 與後端 RESTful API 溝通的封裝模組。
// 容器部署時，/api 由 Nginx 反向代理至後端服務（同源，無 CORS 問題）。

const BASE = '/api'

async function handle(res) {
  const body = await res.json().catch(() => ({}))
  if (!res.ok || body.success === false) {
    const msg = body && body.message ? body.message : `請求失敗 (${res.status})`
    throw new Error(msg)
  }
  return body.data
}

export async function fetchSeats() {
  const res = await fetch(`${BASE}/seats`)
  return handle(res)
}

export async function fetchEmployees() {
  const res = await fetch(`${BASE}/employees`)
  return handle(res)
}

export async function saveSeating(assignments) {
  const res = await fetch(`${BASE}/seats/save`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ assignments })
  })
  return handle(res)
}
