import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { buildSeed } from '@/data/seed'
import { addDays, todayISO } from '@/lib/format'
import { bookingApi, carApi, couponApi, ownerApi, userApi } from '@/services/api'
import { useAuth } from './AuthContext'

/**
 * StoreContext kết nối Backend REST API (/api/cars, /api/bookings, /api/discounts, /api/renters)
 * và giữ fallback localStorage cho các tính năng chưa có bảng DB (drivers, reviews, favorites, compare).
 */
const LOCAL_KEY = 'rc_local_v1'
const Ctx = createContext(null)
export const useStore = () => useContext(Ctx)

const loadLocal = () => {
  try {
    const raw = localStorage.getItem(LOCAL_KEY)
    if (raw) return JSON.parse(raw)
  } catch {
    /* tạo mới nếu hỏng */
  }
  const seed = buildSeed()
  return {
    drivers: seed.drivers,
    reviews: seed.reviews,
    favorites: seed.favorites || [],
    compare: seed.compare || [],
  }
}

const uid = (p) => p + Math.random().toString(36).slice(2, 9)
const ACTIVE = ['pending', 'confirmed', 'ongoing']
const overlap = (aFrom, aTo, bFrom, bTo) => aFrom < bTo && aTo > bFrom

const upsertLocal = (list, item, prefix) => {
  if (item.id && list.some((x) => x.id === item.id)) return list.map((x) => (x.id === item.id ? { ...x, ...item } : x))
  return [{ ...item, id: item.id || uid(prefix) }, ...list]
}

export function StoreProvider({ children }) {
  const { user, isAdmin, isOwner } = useAuth()

  const [cars, setCars] = useState([])
  const [carsLoading, setCarsLoading] = useState(true)
  const [bookings, setBookings] = useState([])
  const [coupons, setCoupons] = useState([])
  const [users, setUsers] = useState([])
  const [ownerApiError, setOwnerApiError] = useState(false) // BE chưa có API chủ xe
  const [busyMap, setBusyMap] = useState({})
  const [local, setLocal] = useState(loadLocal)

  useEffect(() => {
    try {
      localStorage.setItem(LOCAL_KEY, JSON.stringify(local))
    } catch {
      /* bỏ qua */
    }
  }, [local])

  const patchLocal = useCallback((key, fn) => setLocal((d) => ({ ...d, [key]: fn(d[key]) })), [])

  // Tải danh sách xe công khai khi khởi động
  useEffect(() => {
    carApi
      .list()
      .then(setCars)
      .catch(() => setCars([]))
      .finally(() => setCarsLoading(false))
  }, [])

  // Tải dữ liệu theo phiên đăng nhập (người thuê / chủ xe / admin)
  useEffect(() => {
    let active = true
    if (!user) {
      setBookings([])
      setUsers([])
      couponApi
        .active()
        .then((list) => active && setCoupons(list))
        .catch(() => active && setCoupons([]))
      return () => {
        active = false
      }
    }

    if (isAdmin) {
      Promise.allSettled([bookingApi.list(), couponApi.all(), userApi.listRenters(), userApi.listOwners()]).then(([bRes, cRes, uRes, oRes]) => {
        if (!active) return
        if (bRes.status === 'fulfilled') setBookings(bRes.value)
        if (cRes.status === 'fulfilled') setCoupons(cRes.value)
        setUsers([...(uRes.value || []), ...(oRes.value || [])])
      })
    } else if (isOwner) {
      setBookings([])
      Promise.allSettled([ownerApi.bookings(), ownerApi.cars()]).then(([bRes, cRes]) => {
        if (!active) return
        setOwnerApiError(bRes.status === 'rejected' || cRes.status === 'rejected')
        if (bRes.status === 'fulfilled') setBookings(bRes.value)
        // Gộp xe của chủ (kể cả xe chờ duyệt) vào danh sách chung
        if (cRes.status === 'fulfilled') {
          setCars((prev) => [...cRes.value, ...prev.filter((c) => !cRes.value.some((m) => m.id === c.id))])
        }
        setUsers([user])
      })
    } else {
      Promise.allSettled([bookingApi.mine(), couponApi.active()]).then(([bRes, cRes]) => {
        if (!active) return
        if (bRes.status === 'fulfilled') setBookings(bRes.value)
        if (cRes.status === 'fulfilled') setCoupons(cRes.value)
        setUsers([user])
      })
    }

    return () => {
      active = false
    }
  }, [user, isAdmin, isOwner])

  // ---------- Truy vấn ----------
  const getCar = useCallback((id) => cars.find((c) => c.id === String(id)), [cars])
  const getUser = useCallback((id) => users.find((u) => u.id === String(id)), [users])

  // Xe người thuê được thấy: đã được duyệt và chủ xe không bị khóa
  const isListed = useCallback((c) => c.status !== 'pending' && !users.some((u) => u.id === c.ownerId && u.blocked), [users])
  const publicCars = useMemo(() => cars.filter(isListed), [cars, isListed])

  const ratings = useMemo(() => {
    const m = {}
    local.reviews.forEach((r) => {
      const x = (m[r.carId] ||= { sum: 0, count: 0 })
      x.sum += r.rating
      x.count += 1
    })
    return m
  }, [local.reviews])

  const ratingOf = useCallback(
    (id) => {
      const x = ratings[id]
      return x ? { avg: x.sum / x.count, count: x.count } : { avg: 0, count: 0 }
    },
    [ratings],
  )

  const loadBusyDates = useCallback(async (carId) => {
    try {
      const ranges = await carApi.busyDates(carId)
      setBusyMap((m) => ({ ...m, [String(carId)]: ranges }))
      return ranges
    } catch {
      return []
    }
  }, [])

  const busyRanges = useCallback(
    (carId) => {
      const id = String(carId)
      const fromBookings = bookings
        .filter((b) => b.carId === id && ACTIVE.includes(b.status))
        .map((b) => ({ from: b.from, to: b.to }))
      const merged = fromBookings.length ? fromBookings : busyMap[id] || []
      return [...merged].sort((a, b) => a.from.localeCompare(b.from))
    },
    [bookings, busyMap],
  )

  // Trạng thái xe trong khoảng ngày: available | booked | maintenance
  const carState = useCallback(
    (car, from, to) => {
      if (car.status === 'maintenance' || !isListed(car)) return { state: 'maintenance' }
      const f = from || todayISO()
      const t = to && to > f ? to : addDays(f, 1)
      const ranges = busyRanges(car.id)
      const hit = ranges.find((b) => overlap(f, t, b.from, b.to))
      return hit ? { state: 'booked', until: hit.to } : { state: 'available' }
    },
    [busyRanges, isListed],
  )

  // ---------- Thao tác Backend API ----------
  const saveCar = useCallback(
    async (car) => {
      const old = car.id ? cars.find((c) => c.id === String(car.id)) : null
      const exists = !!old
      // BE ghi đè toàn bộ xe khi sửa, nên luôn gửi đủ các trường (vd. nút duyệt chỉ đổi status)
      const data = { ...old, ...car }
      const saved = isOwner
        ? await (exists ? ownerApi.updateCar(car.id, data) : ownerApi.createCar(data))
        : await (exists ? carApi.update(car.id, data) : carApi.create(data))
      setCars((prev) => (exists ? prev.map((c) => (c.id === saved.id ? saved : c)) : [saved, ...prev]))
      return saved
    },
    [cars, isOwner],
  )

  const deleteCar = useCallback(
    async (id) => {
      await (isOwner ? ownerApi.removeCar(id) : carApi.remove(id))
      setCars((prev) => prev.filter((c) => c.id !== String(id)))
    },
    [isOwner],
  )

  const createBooking = useCallback(async (data) => {
    const created = await bookingApi.create(data)
    setBookings((prev) => [created, ...prev])
    if (data.couponCode) {
      setCoupons((prev) =>
        prev.map((c) => (c.code === data.couponCode.toUpperCase() ? { ...c, used: c.used + 1 } : c)),
      )
    }
    return created
  }, [])

  const updateBooking = useCallback(
    async (id, patch) => {
      let updated = null
      const extra = {
        ...(patch.paymentStatus ? { paymentStatus: patch.paymentStatus.toUpperCase() } : {}),
        ...(patch.actualKm != null ? { actualKm: patch.actualKm } : {}),
      }
      if (patch.status && isOwner) {
        updated = await ownerApi.setStatus(id, patch.status, extra)
      } else if (patch.status === 'cancelled' && !isAdmin) {
        updated = await bookingApi.cancel(id)
      } else if (patch.status) {
        updated = await bookingApi.setStatus(id, patch.status, extra)
      }
      // Số liệu BE trả về được ưu tiên hơn số FE tự tính
      setBookings((prev) =>
        prev.map((b) => (b.id === String(id) ? { ...b, ...patch, ...(updated || {}) } : b)),
      )
      return updated
    },
    [isAdmin, isOwner],
  )

  const saveUser = useCallback(async (u) => {
    if (u.blocked !== undefined) {
      await userApi.setBlocked(u.id, u.blocked)
    }
    setUsers((prev) => prev.map((x) => (x.id === String(u.id) ? { ...x, ...u } : x)))
  }, [])

  const saveCoupon = useCallback(
    async (x) => {
      const exists = x.id && coupons.some((c) => c.id === String(x.id))
      const saved = exists ? await couponApi.update(x.id, x) : await couponApi.create(x)
      setCoupons((prev) => (exists ? prev.map((c) => (c.id === saved.id ? saved : c)) : [saved, ...prev]))
      return saved
    },
    [coupons],
  )

  const deleteCoupon = useCallback(async (id) => {
    await couponApi.remove(id)
    setCoupons((prev) => prev.filter((c) => c.id !== String(id)))
  }, [])

  // ---------- Thao tác Local Fallback (Drivers, Reviews, Favorites, Compare) ----------
  const saveDriver = useCallback((x) => patchLocal('drivers', (l) => upsertLocal(l, x, 'd')), [patchLocal])
  const deleteDriver = useCallback((id) => patchLocal('drivers', (l) => l.filter((x) => x.id !== id)), [patchLocal])

  const addReview = useCallback(
    (r) => patchLocal('reviews', (l) => [{ ...r, id: uid('r'), date: todayISO() }, ...l]),
    [patchLocal],
  )

  const toggleFav = useCallback(
    (id) => patchLocal('favorites', (l) => (l.includes(id) ? l.filter((x) => x !== id) : [...l, id])),
    [patchLocal],
  )
  const toggleCompare = useCallback(
    (id) => patchLocal('compare', (l) => (l.includes(id) ? l.filter((x) => x !== id) : l.length >= 3 ? l : [...l, id])),
    [patchLocal],
  )
  const clearCompare = useCallback(() => patchLocal('compare', () => []), [patchLocal])

  const resetDemo = useCallback(() => {
    const seed = buildSeed()
    setLocal({
      drivers: seed.drivers,
      reviews: seed.reviews,
      favorites: seed.favorites || [],
      compare: seed.compare || [],
    })
  }, [])

  const value = useMemo(
    () => ({
      cars,
      carsLoading,
      publicCars,
      isListed,
      ownerApiError,
      bookings,
      coupons,
      users,
      drivers: local.drivers,
      reviews: local.reviews,
      favorites: local.favorites,
      compare: local.compare,
      getCar,
      getUser,
      ratingOf,
      busyRanges,
      loadBusyDates,
      carState,
      saveCar,
      deleteCar,
      createBooking,
      updateBooking,
      saveUser,
      saveDriver,
      deleteDriver,
      saveCoupon,
      deleteCoupon,
      addReview,
      toggleFav,
      toggleCompare,
      clearCompare,
      resetDemo,
    }),
    [
      cars,
      carsLoading,
      publicCars,
      isListed,
      ownerApiError,
      bookings,
      coupons,
      users,
      local,
      getCar,
      getUser,
      ratingOf,
      busyRanges,
      loadBusyDates,
      carState,
      saveCar,
      deleteCar,
      createBooking,
      updateBooking,
      saveUser,
      saveDriver,
      deleteDriver,
      saveCoupon,
      deleteCoupon,
      addReview,
      toggleFav,
      toggleCompare,
      clearCompare,
      resetDemo,
    ],
  )

  return <Ctx.Provider value={value}>{children}</Ctx.Provider>
}
