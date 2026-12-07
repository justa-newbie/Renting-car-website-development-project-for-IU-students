import { http } from './http'

const toStrId = (v) => (v === undefined || v === null ? '' : String(v))
const toDateStr = (v) => (v ? String(v).slice(0, 10) : '')

export const normalizeUser = (raw) => {
  if (!raw) return null
  const u = raw.user || raw
  const roleRaw = (u.role || 'user').toString().toLowerCase()
  return {
    id: toStrId(u.id ?? u.userId),
    name: u.name || u.fullName || '',
    email: u.email || '',
    phone: u.phone || u.phoneNumber || '',
    role: roleRaw === 'admin' || roleRaw === 'owner' ? roleRaw : 'user', // BE gọi người thuê là RENTER
    blocked: u.blocked !== undefined ? Boolean(u.blocked) : u.active === false,
    license: u.license ?? u.driverLicense?.licenseNumber ?? '',
    createdAt: toDateStr(u.createdAt),
  }
}

export const normalizeCar = (c) => {
  if (!c) return null
  return {
    id: toStrId(c.id ?? c.carId),
    brand: c.brand || '',
    model: c.model || '',
    year: Number(c.year || 2024),
    seats: Number(c.seats || 4),
    type: (c.type || 'sedan').toLowerCase(),
    color: (c.color || 'white').toLowerCase(),
    fuel: (c.fuel || 'gasoline').toLowerCase(),
    transmission: (c.transmission || 'auto').toLowerCase(),
    pricePerDay: Number(c.pricePerDay || 0),
    driverOnly: Boolean(c.driverOnly),
    driverFee: Number(c.driverFee || 0),
    deposit: Number(c.deposit || 0),
    kmLimit: Number(c.kmLimit || 0),
    pricePerKm: Number(c.pricePerKm || 0),
    ownerId: toStrId(c.ownerId ?? c.owner?.userId),
    city: c.city || '',
    plate: c.plate || '',
    status: (c.status || 'active').toLowerCase(),
    features: Array.isArray(c.features) ? c.features : [],
    isNew: Boolean(c.isNew ?? c.new),
    image: c.image || `/cars/c${c.carId ?? c.id ?? 1}.jpg`,
    createdAt: toDateStr(c.createdAt),
  }
}

export const normalizeBooking = (b) => {
  if (!b) return null
  return {
    id: toStrId(b.id ?? b.bookingId),
    code: b.code || b.bookingCode || '',
    carId: toStrId(b.carId ?? b.car?.carId),
    userId: toStrId(b.userId ?? b.renter?.userId),
    from: toDateStr(b.from ?? b.startDate),
    to: toDateStr(b.to ?? b.endDate),
    withDriver: Boolean(b.withDriver),
    driverId: b.driverId ?? null,
    extras: Array.isArray(b.extras) ? b.extras : [],
    couponCode: b.couponCode || b.discount?.code || '',
    pickup: b.pickup || b.pickupLocation || '',
    contact: b.contact || {
      name: b.renter?.fullName || '',
      phone: b.renter?.phoneNumber || '',
      email: b.renter?.email || '',
      license: b.renter?.driverLicense?.licenseNumber || '',
    },
    payment: (b.payment || b.paymentMethod || 'cash').toLowerCase(),
    paymentStatus: (b.paymentStatus || 'unpaid').toLowerCase(),
    status: (b.status || 'pending').toLowerCase(),
    note: b.note || '',
    days: Number(b.days || 1),
    kmIncluded: Number(b.kmIncluded || 0),
    pricePerKm: Number(b.pricePerKm || 0),
    actualKm: b.actualKm ?? null,
    extraKm: Number(b.extraKm || 0),
    kmFee: Number(b.kmFee || 0),
    base: Number(b.base ?? b.subtotal ?? b.totalPrice ?? 0),
    driverFee: Number(b.driverFee || 0),
    extrasFee: Number(b.extrasFee || 0),
    subtotal: Number(b.subtotal ?? b.totalPrice ?? 0),
    discount: Number(b.discount ?? b.discountAmount ?? 0),
    total: Number(b.total ?? b.finalPrice ?? 0),
    deposit: Number(b.deposit || 0),
    createdAt: toDateStr(b.createdAt),
  }
}

export const normalizeCoupon = (d) => {
  if (!d) return null
  return {
    id: toStrId(d.id ?? d.discountId),
    code: d.code || '',
    type: (d.type || 'percent').toLowerCase(),
    value: Number(d.value || 0),
    maxDiscount: Number(d.maxDiscount || 0),
    minTotal: Number(d.minTotal || 0),
    expiresAt: toDateStr(d.expiresAt),
    usageLimit: Number(d.usageLimit || 0),
    used: Number(d.used ?? d.usedCount ?? 0),
    active: d.active !== false,
    descVi: d.descVi || d.description || '',
    descEn: d.descEn || d.description || '',
  }
}

export const authApi = {
  async login(email, password) {
    const r = await http.post('/auth/login', { email, password })
    return normalizeUser(r)
  },
  async register(data) {
    const r = await http.post('/auth/register', data)
    return normalizeUser(r)
  },
  logout: () => http.post('/auth/logout'),
  async me() {
    const r = await http.get('/users/me')
    return normalizeUser(r)
  },
  async updateMe(data) {
    const r = await http.patch('/users/me', data)
    return normalizeUser(r)
  },
  changePassword: (oldPassword, newPassword) => http.put('/users/me/password', { oldPassword, newPassword }),
}

// BE tự quản lý id và ngày tạo; gửi createdAt dạng 'YYYY-MM-DD' làm BE lỗi 500
const carBody = ({ id, createdAt, ...data }) => ({ ...data, status: (data.status || 'active').toUpperCase() })

export const carApi = {
  list: async (filters) => (await http.get('/cars', filters)).map(normalizeCar),
  get: async (id) => normalizeCar(await http.get(`/cars/${id}`)),
  busyDates: (id) => http.get(`/cars/${id}/busy-dates`),
  create: async (data) => normalizeCar(await http.post('/cars', carBody(data))),
  update: async (id, data) => normalizeCar(await http.put(`/cars/${id}`, carBody(data))),
  remove: (id) => http.delete(`/cars/${id}`),
}

// Chủ xe: BE tự lấy người đang đăng nhập, FE không gửi ownerId để phân quyền
export const ownerApi = {
  cars: async () => (await http.get('/owner/cars')).map(normalizeCar),
  createCar: async (data) => normalizeCar(await http.post('/owner/cars', carBody(data))),
  updateCar: async (id, data) => normalizeCar(await http.put(`/owner/cars/${id}`, carBody(data))),
  removeCar: (id) => http.delete(`/owner/cars/${id}`),
  bookings: async () => (await http.get('/owner/bookings')).map(normalizeBooking),
  setStatus: async (id, status, extra = {}) =>
    normalizeBooking(await http.patch(`/owner/bookings/${id}/status`, { status: status.toUpperCase(), ...extra })),
}

export const bookingApi = {
  create: async (data) =>
    normalizeBooking(
      await http.post('/bookings', {
        ...data,
        carId: Number(data.carId),
      }),
    ),
  mine: async () => (await http.get('/bookings/me')).map(normalizeBooking),
  list: async (params) => (await http.get('/bookings', params)).map(normalizeBooking),
  get: async (code) => normalizeBooking(await http.get(`/bookings/${code}`)),
  setStatus: async (id, status, extra = {}) =>
    normalizeBooking(await http.patch(`/bookings/${id}/status`, { status: status.toUpperCase(), ...extra })),
  cancel: async (id) => normalizeBooking(await http.post(`/bookings/${id}/cancel`)),
}

export const couponApi = {
  active: async () => (await http.get('/discounts')).map(normalizeCoupon),
  all: async () => (await http.get('/discounts/all')).map(normalizeCoupon),
  check: (code, subtotal) => http.post('/discounts/check', { code, subtotal }),
  create: async (data) =>
    normalizeCoupon(
      await http.post('/discounts', {
        ...data,
        type: (data.type || 'percent').toUpperCase(),
        description: data.description || data.descVi || data.descEn || '',
      }),
    ),
  update: async (id, data) =>
    normalizeCoupon(
      await http.put(`/discounts/${id}`, {
        ...data,
        type: (data.type || 'percent').toUpperCase(),
        description: data.description || data.descVi || data.descEn || '',
      }),
    ),
  remove: (id) => http.delete(`/discounts/${id}`),
}

export const userApi = {
  listRenters: async () => (await http.get('/renters')).map(normalizeUser),
  listOwners: async () => (await http.get('/owners')).map((u) => ({ ...normalizeUser(u), role: 'owner' })),
  setBlocked: (id, blocked) => http.patch(`/users/${id}/status`, { active: !blocked }),
}
