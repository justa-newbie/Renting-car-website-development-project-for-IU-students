// Chế độ demo: dùng khi không kết nối được backend (ví dụ bản trên Netlify).
// Giả lập các API mà FE đang gọi, trả về đúng dạng JSON như Spring Boot.
// Dữ liệu ban đầu chụp từ database thật (demo-data.json), sau đó lưu trong localStorage của trình duyệt.
import seed from './demo-data.json'
import { settleKm } from '@/lib/pricing'
import { ApiError } from './http'

const DB_KEY = 'rc_demo_db_v1'
const SESSION_KEY = 'rc_demo_session'
const ACTIVE = ['pending', 'confirmed', 'ongoing']

const pad = (n) => String(n).padStart(2, '0')
const isoDay = (d) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
const today = () => isoDay(new Date())
const shift = (v, days) => {
  if (!v) return v
  const d = new Date(String(v).slice(0, 10) + 'T00:00:00')
  d.setDate(d.getDate() + days)
  return isoDay(d)
}
const clone = (x) => JSON.parse(JSON.stringify(x))

// Ngày trong dữ liệu mẫu tính theo ngày chụp; dời theo hôm nay để lịch đặt xe luôn còn mới
function freshDb() {
  const db = clone(seed)
  const days = Math.round((new Date(today()) - new Date(db.snapDate)) / 86400000)
  db.bookings.forEach((b) => {
    b.from = shift(b.from, days)
    b.to = shift(b.to, days)
    b.createdAt = shift(b.createdAt, days)
  })
  db.discounts.forEach((d) => (d.expiresAt = shift(d.expiresAt, days)))
  db.cars.forEach((c) => (c.createdAt = shift(c.createdAt, days)))
  db.users.forEach((u) => (u.createdAt = shift(u.createdAt, days)))
  delete db.snapDate
  return db
}

let db = null
const load = () => {
  if (db) return db
  try {
    db = JSON.parse(localStorage.getItem(DB_KEY))
  } catch {
    db = null
  }
  if (!db?.cars) db = freshDb()
  return db
}
const save = () => {
  try {
    localStorage.setItem(DB_KEY, JSON.stringify(db))
  } catch {
    /* bộ nhớ đầy: vẫn chạy được trong phiên này */
  }
}

export function resetDemo() {
  localStorage.removeItem(DB_KEY)
  localStorage.removeItem(SESSION_KEY)
  db = null
}

const nextId = (list, key) => list.reduce((m, x) => Math.max(m, Number(x[key]) || 0), 0) + 1

async function sha256(text) {
  const buf = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(text))
  return [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, '0')).join('')
}

// ---------- Người dùng ----------
const roleName = (u) => (u.role === 'ADMIN' ? 'ADMIN' : u.role === 'OWNER' ? 'OWNER' : 'USER')
const userDto = (u) => ({
  id: u.userId,
  name: u.fullName,
  email: u.email,
  phone: u.phoneNumber,
  role: roleName(u).toLowerCase(),
  blocked: !u.active,
  license: u.license || '',
  createdAt: u.createdAt,
})
const accountDto = (u) => ({
  userId: u.userId,
  fullName: u.fullName,
  email: u.email,
  phoneNumber: u.phoneNumber,
  role: u.role,
  active: u.active,
  createdAt: u.createdAt,
  driverLicense: u.license ? { licenseNumber: u.license } : null,
})

const fail = (status, message, code) => {
  throw new ApiError(status, code || 'HTTP_' + status, message)
}
const me = () => {
  const id = Number(localStorage.getItem(SESSION_KEY))
  return load().users.find((u) => u.userId === id) || null
}
const needUser = () => me() || fail(401, 'Unauthorized')
const needRole = (role) => {
  const u = needUser()
  if (u.role !== role) fail(403, 'Forbidden')
  return u
}

// ---------- Xe ----------
const findCar = (id) => load().cars.find((c) => String(c.carId) === String(id)) || fail(404, 'Car not found.')
const carStatus = (s) => String(s || 'ACTIVE').toUpperCase()

function writeCar(old, body, owner) {
  const { id, ownerId, owner: _o, carId, ...data } = body
  const car = { ...(old || {}), ...data, status: carStatus(data.status), new: Boolean(data.isNew ?? old?.new) }
  if (!old) {
    car.carId = nextId(load().cars, 'carId')
    car.createdAt = today()
    car.image = car.image || `/cars/c${((car.carId - 1) % 24) + 1}.jpg`
  }
  if (owner !== undefined) car.owner = owner
  return car
}
const ownerRef = (id) => {
  const u = load().users.find((x) => String(x.userId) === String(id) && x.role === 'OWNER')
  return u ? { userId: u.userId, fullName: u.fullName } : null
}

// ---------- Đơn đặt xe ----------
const findBooking = (id) =>
  load().bookings.find((b) => String(b.id) === String(id) || b.code === id) || fail(404, 'Booking not found.')
const overlap = (aFrom, aTo, bFrom, bTo) => aFrom < bTo && aTo > bFrom

function setStatus(b, body) {
  const status = String(body.status || '').toLowerCase()
  if (!status) fail(400, 'status is required.')
  b.status = status
  if (body.paymentStatus) b.paymentStatus = String(body.paymentStatus).toLowerCase()
  if (status === 'completed' && body.actualKm != null) Object.assign(b, settleKm(b, body.actualKm))
  save()
  return b
}

function createBooking(body) {
  const u = needUser()
  const car = findCar(body.carId)
  if (car.status !== 'ACTIVE') fail(400, 'This car is not available for booking.')
  if (!body.from || !body.to || body.to <= body.from) fail(400, 'End date must be after start date.')
  if (body.from < today()) fail(400, 'Start date cannot be in the past.')
  const busy = load().bookings.some(
    (b) => String(b.carId) === String(car.carId) && ACTIVE.includes(b.status) && overlap(body.from, body.to, b.from, b.to),
  )
  if (busy) fail(400, 'The car is already booked for these dates.')

  const code = 'IU' + Math.random().toString(16).slice(2, 8).toUpperCase()
  const b = {
    ...body,
    id: nextId(load().bookings, 'id'),
    code,
    carId: car.carId,
    userId: u.userId,
    status: 'pending',
    payment: String(body.payment || 'cash').toLowerCase(),
    paymentStatus: String(body.paymentStatus || 'unpaid').toLowerCase(),
    createdAt: today(),
  }
  if (body.couponCode) {
    const d = load().discounts.find((x) => x.code === body.couponCode.toUpperCase())
    if (d) d.usedCount = (d.usedCount || 0) + 1
  }
  load().bookings.unshift(b)
  save()
  return b
}

// ---------- Mã giảm giá ----------
const couponActive = (d) => d.active && (!d.expiresAt || d.expiresAt >= today())
function writeCoupon(old, body) {
  const d = {
    discountId: old?.discountId ?? nextId(load().discounts, 'discountId'),
    code: String(body.code || '').trim().toUpperCase(),
    type: String(body.type || 'PERCENT').toUpperCase(),
    value: Number(body.value || 0),
    maxDiscount: Number(body.maxDiscount || 0),
    minTotal: Number(body.minTotal || 0),
    expiresAt: body.expiresAt || null,
    usageLimit: Number(body.usageLimit || 0),
    usedCount: old?.usedCount || 0,
    active: body.active !== false,
    description: body.description || '',
  }
  if (!d.code) fail(400, 'Code is required.')
  if (load().discounts.some((x) => x.code === d.code && x.discountId !== d.discountId)) fail(409, 'Code already exists.')
  return d
}

// ---------- Bảng định tuyến ----------
const routes = [
  ['POST', /^\/auth\/login$/, async (_, body) => {
    const u = load().users.find((x) => x.email.toLowerCase() === String(body.email || '').trim().toLowerCase())
    if (!u || !u.pw || u.pw !== (await sha256(String(body.password || '')))) fail(401, 'Invalid email or password.')
    if (!u.active) fail(403, 'This account is blocked.', 'ACCOUNT_BLOCKED')
    localStorage.setItem(SESSION_KEY, String(u.userId))
    return { role: roleName(u), user: userDto(u), email: u.email, userId: u.userId, fullName: u.fullName, message: 'Login successful' }
  }],
  ['POST', /^\/auth\/register$/, async (_, body) => {
    const email = String(body.email || '').trim().toLowerCase()
    if (!email || !body.password) fail(400, 'Email and password are required.')
    if (load().users.some((x) => x.email.toLowerCase() === email)) fail(409, 'Email already registered.', 'EMAIL_EXISTS')
    const u = {
      userId: nextId(load().users, 'userId'),
      role: body.role === 'owner' ? 'OWNER' : 'RENTER',
      fullName: body.name || body.fullName || '',
      email,
      phoneNumber: body.phone || body.phoneNumber || '',
      active: true,
      createdAt: today(),
      license: '',
      pw: await sha256(String(body.password)),
    }
    load().users.push(u)
    save()
    localStorage.setItem(SESSION_KEY, String(u.userId))
    return { role: roleName(u), user: userDto(u), email: u.email, userId: u.userId, fullName: u.fullName, message: 'Registered' }
  }],
  ['POST', /^\/auth\/logout$/, () => {
    localStorage.removeItem(SESSION_KEY)
    return null
  }],
  ['GET', /^\/users\/me$/, () => userDto(needUser())],
  ['PATCH', /^\/users\/me$/, (_, body) => {
    const u = needUser()
    if (body.name !== undefined) u.fullName = body.name
    if (body.phone !== undefined) u.phoneNumber = body.phone
    if (body.license !== undefined) u.license = body.license
    save()
    return userDto(u)
  }],
  ['PUT', /^\/users\/me\/password$/, async (_, body) => {
    const u = needUser()
    if (u.pw !== (await sha256(String(body.oldPassword || '')))) fail(400, 'Current password is wrong.')
    u.pw = await sha256(String(body.newPassword || ''))
    save()
    return { message: 'Password changed' }
  }],
  ['PATCH', /^\/users\/(\d+)\/status$/, ([id], body) => {
    needRole('ADMIN')
    const u = load().users.find((x) => String(x.userId) === id) || fail(404, 'User not found.')
    u.active = body.active !== false
    save()
    return accountDto(u)
  }],
  ['GET', /^\/renters$/, () => (needRole('ADMIN'), load().users.filter((u) => u.role === 'RENTER').map(accountDto))],
  ['GET', /^\/owners$/, () => (needRole('ADMIN'), load().users.filter((u) => u.role === 'OWNER').map(accountDto))],

  ['GET', /^\/cars$/, () => load().cars],
  ['GET', /^\/cars\/(\d+)$/, ([id]) => findCar(id)],
  ['GET', /^\/cars\/(\d+)\/busy-dates$/, ([id]) =>
    load()
      .bookings.filter((b) => String(b.carId) === id && ACTIVE.includes(b.status))
      .map((b) => ({ from: b.from, to: b.to }))],
  ['POST', /^\/cars$/, (_, body) => {
    needRole('ADMIN')
    const car = writeCar(null, body, body.ownerId ? ownerRef(body.ownerId) : null)
    load().cars.unshift(car)
    save()
    return car
  }],
  ['PUT', /^\/cars\/(\d+)$/, ([id], body) => {
    needRole('ADMIN')
    const list = load().cars
    const i = list.findIndex((c) => String(c.carId) === id)
    if (i < 0) fail(404, 'Car not found.')
    list[i] = writeCar(list[i], body)
    save()
    return list[i]
  }],
  ['DELETE', /^\/cars\/(\d+)$/, ([id]) => {
    needRole('ADMIN')
    if (load().bookings.some((b) => String(b.carId) === id && ACTIVE.includes(b.status)))
      fail(409, 'This car has active bookings and cannot be deleted.')
    db.cars = db.cars.filter((c) => String(c.carId) !== id)
    save()
    return null
  }],

  ['GET', /^\/owner\/cars$/, () => {
    const u = needRole('OWNER')
    return load().cars.filter((c) => c.owner?.userId === u.userId)
  }],
  ['POST', /^\/owner\/cars$/, (_, body) => {
    const u = needRole('OWNER')
    const car = writeCar(null, { ...body, status: 'PENDING' }, { userId: u.userId, fullName: u.fullName })
    load().cars.unshift(car)
    save()
    return car
  }],
  ['PUT', /^\/owner\/cars\/(\d+)$/, ([id], body) => {
    const u = needRole('OWNER')
    const list = load().cars
    const i = list.findIndex((c) => String(c.carId) === id)
    if (i < 0) fail(404, 'Car not found.')
    if (list[i].owner?.userId !== u.userId) fail(403, 'This car does not belong to you.')
    let status = carStatus(body.status)
    if (list[i].status === 'PENDING') status = 'PENDING'
    else if (!['ACTIVE', 'HIDDEN', 'MAINTENANCE'].includes(status)) status = list[i].status
    list[i] = writeCar(list[i], { ...body, status })
    save()
    return list[i]
  }],
  ['DELETE', /^\/owner\/cars\/(\d+)$/, ([id]) => {
    const u = needRole('OWNER')
    const car = findCar(id)
    if (car.owner?.userId !== u.userId) fail(403, 'This car does not belong to you.')
    if (load().bookings.some((b) => String(b.carId) === id && ACTIVE.includes(b.status)))
      fail(409, 'This car has active bookings and cannot be deleted.')
    db.cars = db.cars.filter((c) => String(c.carId) !== id)
    save()
    return null
  }],
  ['GET', /^\/owner\/bookings$/, () => {
    const u = needRole('OWNER')
    const mine = new Set(load().cars.filter((c) => c.owner?.userId === u.userId).map((c) => c.carId))
    return load()
      .bookings.filter((b) => mine.has(Number(b.carId)))
      .sort((a, b) => String(b.createdAt).localeCompare(String(a.createdAt)))
  }],
  ['PATCH', /^\/owner\/bookings\/(\d+)\/status$/, ([id], body) => {
    const u = needRole('OWNER')
    const b = findBooking(id)
    if (findCar(b.carId).owner?.userId !== u.userId) fail(403, 'This car does not belong to you.')
    if (!['CONFIRMED', 'ONGOING', 'COMPLETED', 'CANCELLED'].includes(String(body.status).toUpperCase()))
      fail(400, 'Invalid status: ' + body.status)
    return setStatus(b, body)
  }],

  ['GET', /^\/bookings$/, () => (needRole('ADMIN'), load().bookings)],
  ['GET', /^\/bookings\/me$/, () => {
    const u = needUser()
    return load().bookings.filter((b) => b.userId === u.userId)
  }],
  ['GET', /^\/bookings\/([\w-]+)$/, ([code]) => {
    const u = needUser()
    const b = findBooking(code)
    if (u.role !== 'ADMIN' && b.userId !== u.userId) fail(403, 'Forbidden')
    return b
  }],
  ['POST', /^\/bookings$/, (_, body) => createBooking(body)],
  ['PATCH', /^\/bookings\/(\d+)\/status$/, ([id], body) => (needRole('ADMIN'), setStatus(findBooking(id), body))],
  ['POST', /^\/bookings\/(\d+)\/cancel$/, ([id]) => {
    const u = needUser()
    const b = findBooking(id)
    if (b.userId !== u.userId && u.role !== 'ADMIN') fail(403, 'Forbidden')
    if (!['pending', 'confirmed'].includes(b.status)) fail(400, 'This booking can no longer be cancelled.')
    return setStatus(b, { status: 'cancelled' })
  }],

  ['GET', /^\/discounts$/, () => load().discounts.filter(couponActive)],
  ['GET', /^\/discounts\/all$/, () => (needRole('ADMIN'), load().discounts)],
  ['POST', /^\/discounts\/check$/, (_, body) => {
    const d = load().discounts.find((x) => x.code === String(body.code || '').trim().toUpperCase())
    if (!d || !couponActive(d)) fail(400, 'Invalid or expired code.')
    const subtotal = Number(body.subtotal || 0)
    if (d.minTotal && subtotal < d.minTotal) fail(400, 'Order total is below the minimum for this code.')
    if (d.usageLimit && d.usedCount >= d.usageLimit) fail(400, 'This code has been used up.')
    let amount = d.type === 'PERCENT' ? (subtotal * d.value) / 100 : d.value
    if (d.maxDiscount) amount = Math.min(amount, d.maxDiscount)
    return { discount: d, discountAmount: Math.min(amount, subtotal) }
  }],
  ['POST', /^\/discounts$/, (_, body) => {
    needRole('ADMIN')
    const d = writeCoupon(null, body)
    load().discounts.unshift(d)
    save()
    return d
  }],
  ['PUT', /^\/discounts\/(\d+)$/, ([id], body) => {
    needRole('ADMIN')
    const list = load().discounts
    const i = list.findIndex((d) => String(d.discountId) === id)
    if (i < 0) fail(404, 'Code not found.')
    list[i] = writeCoupon(list[i], body)
    save()
    return list[i]
  }],
  ['DELETE', /^\/discounts\/(\d+)$/, ([id]) => {
    needRole('ADMIN')
    db.discounts = db.discounts.filter((d) => String(d.discountId) !== id)
    save()
    return null
  }],
]

export async function demoRequest(method, path, body) {
  load()
  const clean = path.split('?')[0]
  for (const [m, re, handler] of routes) {
    const hit = m === method && clean.match(re)
    if (hit) return clone(await handler(hit.slice(1), body || {}))
  }
  fail(404, `Demo mode: ${method} ${clean} is not available.`)
}
