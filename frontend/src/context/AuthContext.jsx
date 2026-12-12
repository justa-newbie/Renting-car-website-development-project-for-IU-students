import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { authApi } from '@/services/api'

const Ctx = createContext(null)
export const useAuth = () => useContext(Ctx)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    let active = true
    authApi
      .me()
      .then((u) => {
        if (active) setUser(u)
      })
      .catch(() => {
        if (active) setUser(null)
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
    }
  }, [])

  const login = useCallback(async (email, password) => {
    try {
      const u = await authApi.login(email.trim(), password)
      setUser(u)
      return { ok: true, user: u }
    } catch (err) {
      if (err.status === 403 || err.code === 'ACCOUNT_BLOCKED') {
        return { ok: false, error: 'blocked', message: err.message }
      }
      if (err.status === 429) {
        return { ok: false, error: 'rate_limited', message: err.message }
      }
      return { ok: false, error: 'invalid', message: err.message }
    }
  }, [])

  const register = useCallback(async ({ name, email, phone, password, role }) => {
    try {
      const u = await authApi.register({
        name: name.trim(),
        email: email.trim(),
        phone: phone.trim(),
        password,
        role: role === 'owner' ? 'owner' : 'user',
      })
      setUser(u)
      // BE chưa hỗ trợ chủ xe thì tài khoản vẫn tạo ra là người thuê, cần báo cho người dùng biết
      return { ok: true, user: u, ownerUnsupported: role === 'owner' && u.role !== 'owner' }
    } catch (err) {
      if (err.status === 409) {
        return { ok: false, error: 'exists', code: err.code, message: err.message }
      }
      return { ok: false, error: 'invalid', message: err.message }
    }
  }, [])

  const logout = useCallback(async () => {
    try {
      await authApi.logout()
    } catch {
      /* ignore */
    }
    setUser(null)
  }, [])

  const updateProfile = useCallback(async (patch) => {
    const u = await authApi.updateMe(patch)
    setUser(u)
    return u
  }, [])

  const changePassword = useCallback(async (oldPassword, newPassword) => {
    await authApi.changePassword(oldPassword, newPassword)
  }, [])

  const value = useMemo(
    () => ({
      user,
      loading,
      isAdmin: user?.role === 'admin',
      isOwner: user?.role === 'owner',
      login,
      register,
      logout,
      updateProfile,
      changePassword,
    }),
    [user, loading, login, register, logout, updateProfile, changePassword],
  )
  return <Ctx.Provider value={value}>{children}</Ctx.Provider>
}
