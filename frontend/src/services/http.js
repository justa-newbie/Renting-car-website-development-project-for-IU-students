// Hàm gọi HTTP dùng chung cho mọi API. Đổi địa chỉ BE bằng biến VITE_API_URL (mặc định /api, đã proxy sang cổng 8080).
const BASE = import.meta.env.VITE_API_URL || '/api'

/** Lỗi từ API: status (mã HTTP), code (mã lỗi BE trả về), message */
export class ApiError extends Error {
  constructor(status, code, message) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
  }
}

// Ghép tham số truy vấn, bỏ qua giá trị rỗng. Mảng được nối bằng dấu phẩy.
const query = (params = {}) => {
  const q = new URLSearchParams()
  Object.entries(params).forEach(([k, v]) => {
    if (v === undefined || v === null || v === '' || (Array.isArray(v) && !v.length)) return
    q.set(k, Array.isArray(v) ? v.join(',') : v)
  })
  const s = q.toString()
  return s ? '?' + s : ''
}

// Không có backend (ví dụ bản trên Netlify) thì chuyển sang chế độ demo: dữ liệu mẫu lưu trong trình duyệt.
// Ép bật/tắt bằng VITE_DEMO=true / false. Chỉ kiểm tra một lần khi mở trang.
let demoCheck = null
export function isDemoMode() {
  if (!demoCheck) {
    const forced = import.meta.env.VITE_DEMO
    demoCheck =
      forced === 'true' || forced === 'false'
        ? Promise.resolve(forced === 'true')
        : fetch(BASE + '/cars', { credentials: 'include' })
            .then((r) => !(r.headers.get('content-type') || '').includes('json'))
            .catch(() => true)
  }
  return demoCheck
}

async function request(method, path, { params, body } = {}) {
  if (await isDemoMode()) {
    const { demoRequest } = await import('./demo')
    return demoRequest(method, path, body === undefined ? undefined : JSON.parse(JSON.stringify(body)))
  }

  const headers = {}
  if (body !== undefined) headers['Content-Type'] = 'application/json'

  let res
  try {
    res = await fetch(BASE + path + query(params), {
      method,
      headers,
      credentials: 'include',
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch {
    throw new ApiError(0, 'NETWORK', 'Không kết nối được máy chủ')
  }

  if (res.status === 204) return null
  const data = await res.json().catch(() => null)
  if (!res.ok) {
    throw new ApiError(
      res.status,
      data?.code || 'HTTP_' + res.status,
      data?.message || data?.error || res.statusText,
    )
  }
  return data
}

export const http = {
  get: (path, params) => request('GET', path, { params }),
  post: (path, body) => request('POST', path, { body }),
  put: (path, body) => request('PUT', path, { body }),
  patch: (path, body) => request('PATCH', path, { body }),
  delete: (path) => request('DELETE', path),
}
