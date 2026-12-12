import { useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import { BadgePercent, Eye, EyeOff, Lock, Mail, Phone, ShieldCheck, User, Zap } from 'lucide-react'
import Button from '@/components/ui/Button'
import { Input } from '@/components/ui/Field'
import { CarCutout, ShowroomBackdrop } from '@/components/Showroom'
import { cx } from '@/lib/format'
import Logo from '@/components/Logo'
import { useDocTitle } from '@/components/Guards'
import { useAuth } from '@/context/AuthContext'
import { useI18n } from '@/context/I18nContext'
import { useToast } from '@/context/ToastContext'
import { useDemoMode } from '@/components/DemoBadge'

function Shell({ car, title, subtitle, children, footer }) {
  const { t } = useI18n()
  const perks = [
    [Zap, t('Đặt xe trong 2 phút, xác nhận nhanh', 'Book in 2 minutes, fast confirmation')],
    [BadgePercent, t('Giảm đến 15% cho sinh viên IU', 'Up to 15% off for IU students')],
    [ShieldCheck, t('Giá minh bạch, hủy miễn phí trước 24 giờ', 'Clear prices, free cancellation up to 24h')],
  ]
  return (
    <div className="container-x py-8 lg:py-10">
      <div className="animate-fade-up mx-auto grid max-w-6xl overflow-hidden rounded-[36px] border border-line bg-surface shadow-soft lg:grid-cols-[1.15fr_1fr]">
        {/* Sân khấu bên trái (máy tính) */}
        <div className="relative hidden min-h-[660px] flex-col overflow-hidden p-10 text-white lg:flex">
          <ShowroomBackdrop ghostClass="top-[47%]" />
          <div className="relative z-10">
            <h2 className="max-w-md text-4xl font-extrabold leading-[1.15] tracking-tight">
              {t('Thuê xe nhanh,', 'Fast rentals,')}<br /><span className="text-[#ff5f6a]">{t('giá minh bạch.', 'clear prices.')}</span>
            </h2>
            <ul className="mt-7 space-y-3">
              {perks.map(([Icon, text]) => (
                <li key={text} className="flex w-fit items-center gap-3 rounded-full border border-white/10 bg-white/10 py-2 pl-2 pr-5 text-sm font-medium backdrop-blur-md">
                  <span className="grid size-8 place-items-center rounded-full bg-primary text-onprimary"><Icon className="size-4" /></span>{text}
                </li>
              ))}
            </ul>
          </div>
          <CarCutout car={car} className={cx('relative z-10 mx-auto mb-12 mt-auto', car === 'vf8' ? 'w-full' : 'w-[84%]')} />
        </div>

        <div className="flex flex-col">
          {/* Sân khấu thu gọn (điện thoại) */}
          <div className="relative overflow-hidden px-8 pb-6 pt-5 lg:hidden">
            <ShowroomBackdrop ghostClass="top-6" />
            <CarCutout car={car} className="relative z-10 mx-auto w-full max-w-[300px]" />
          </div>
          <div className="my-auto p-6 sm:p-10">
            <div className="mb-7 hidden lg:block"><Logo /></div>
            <h1 className="text-3xl font-extrabold tracking-tight sm:text-4xl">{title}</h1>
            <p className="mt-2 text-sm text-muted">{subtitle}</p>
            <div className="mt-7">{children}</div>
            <p className="mt-6 text-center text-sm text-muted">{footer}</p>
          </div>
        </div>
      </div>
    </div>
  )
}

const PasswordInput = ({ label, error, value, onChange, autoComplete }) => {
  const [show, setShow] = useState(false)
  return (
    <div className="relative">
      <Input label={label} error={error} icon={Lock} type={show ? 'text' : 'password'} value={value} onChange={onChange} autoComplete={autoComplete} className="pr-11" />
      <button type="button" onClick={() => setShow((v) => !v)} aria-label="toggle" className={`absolute right-3 cursor-pointer text-muted hover:text-fg ${error ? 'top-[38px]' : 'top-[38px]'}`}>
        {show ? <EyeOff className="size-4" /> : <Eye className="size-4" />}
      </button>
    </div>
  )
}

const homeOf = (u) => ({ admin: '/admin', owner: '/owner' })[u.role] || '/'

export function Login() {
  const demo = useDemoMode()
  const { t } = useI18n()
  const { user, login } = useAuth()
  const toast = useToast()
  const nav = useNavigate()
  const loc = useLocation()
  const [f, setF] = useState({ email: '', password: '' })
  const [err, setErr] = useState({})
  useDocTitle(t('Đăng nhập', 'Log in'))

  if (user) return <Navigate to={loc.state?.from || homeOf(user)} replace />

  const submit = async (e) => {
    e.preventDefault()
    const x = {}
    if (!/^\S+@\S+\.\S+$/.test(f.email)) x.email = t('Email chưa hợp lệ', 'Invalid email')
    if (!f.password) x.password = t('Nhập mật khẩu', 'Enter your password')
    setErr(x)
    if (Object.keys(x).length) return
    const r = await login(f.email, f.password)
    if (!r.ok) {
      const msg =
        r.error === 'blocked'
          ? t('Tài khoản đã bị khóa. Liên hệ hỗ trợ.', 'Account is blocked. Contact support.')
          : r.error === 'rate_limited'
            ? t('Đăng nhập sai quá nhiều lần. Vui lòng thử lại sau.', 'Too many failed attempts. Try again later.')
            : t('Email hoặc mật khẩu không đúng', 'Wrong email or password')
      setErr({ password: msg })
      return
    }
    toast(t(`Xin chào, ${r.user.name}!`, `Welcome, ${r.user.name}!`))
    nav(loc.state?.from || homeOf(r.user), { replace: true })
  }

  const fill = (email, password) => setF({ email, password })

  return (
    <Shell car="vf8" title={t('Đăng nhập', 'Log in')} subtitle={t('Chào mừng bạn quay lại IUDrive.', 'Welcome back to IUDrive.')} footer={<>{t('Chưa có tài khoản?', 'No account yet?')} <Link to="/register" className="font-bold text-primary hover:underline">{t('Đăng ký ngay', 'Sign up')}</Link></>}>
      <form onSubmit={submit} className="space-y-4" noValidate>
        <Input label="Email" icon={Mail} type="email" autoComplete="email" value={f.email} onChange={(e) => setF({ ...f, email: e.target.value })} error={err.email} />
        <PasswordInput label={t('Mật khẩu', 'Password')} autoComplete="current-password" value={f.password} onChange={(e) => setF({ ...f, password: e.target.value })} error={err.password} />
        <Button type="submit" size="lg" className="w-full">{t('Đăng nhập', 'Log in')}</Button>
      </form>
      {(import.meta.env.DEV || demo) && <div className="mt-6 rounded-2xl bg-surface2 p-4 text-xs text-muted">
        <p className="mb-2 font-bold text-fg">{t('Tài khoản dùng thử', 'Demo accounts')}</p>
        <div className="flex flex-wrap gap-2">
          <button type="button" onClick={() => fill('user@demo.com', 'user123')} className="cursor-pointer rounded-full bg-surface px-3 py-1.5 font-semibold hover:text-primary">{t('Người thuê', 'Renter')}: user@demo.com</button>
          <button type="button" onClick={() => fill('owner@demo.com', 'owner123')} className="cursor-pointer rounded-full bg-surface px-3 py-1.5 font-semibold hover:text-primary">{t('Chủ xe', 'Owner')}: owner@demo.com</button>
          <button type="button" onClick={() => fill('admin@iudrive.vn', 'admin123')} className="cursor-pointer rounded-full bg-surface px-3 py-1.5 font-semibold hover:text-primary">Admin: admin@iudrive.vn</button>
        </div>
      </div>}
    </Shell>
  )
}

export function Register() {
  const { t } = useI18n()
  const { user, register } = useAuth()
  const toast = useToast()
  const nav = useNavigate()
  const [f, setF] = useState({ name: '', email: '', phone: '', password: '', confirm: '', role: 'user' })
  const [err, setErr] = useState({})
  useDocTitle(t('Đăng ký', 'Sign up'))
  if (user) return <Navigate to={homeOf(user)} replace />
  const set = (k) => (e) => setF((s) => ({ ...s, [k]: e.target.value }))

  const submit = async (e) => {
    e.preventDefault()
    const x = {}
    if (f.name.trim().length < 2) x.name = t('Nhập họ tên', 'Enter your name')
    if (!/^\S+@\S+\.\S+$/.test(f.email)) x.email = t('Email chưa hợp lệ', 'Invalid email')
    if (!/^(0|\+84)\d{9,10}$/.test(f.phone.replace(/\s/g, ''))) x.phone = t('Số điện thoại chưa hợp lệ', 'Invalid phone number')
    if (f.password.length < 6) x.password = t('Mật khẩu ít nhất 6 ký tự', 'At least 6 characters')
    if (f.confirm !== f.password) x.confirm = t('Mật khẩu nhập lại không khớp', 'Passwords do not match')
    setErr(x)
    if (Object.keys(x).length) return
    const r = await register(f)
    if (!r.ok) return setErr({ email: r.message || t('Email hoặc số điện thoại đã được đăng ký', 'This email or phone is already registered') })
    if (r.ownerUnsupported) toast(t('Máy chủ chưa hỗ trợ chủ xe, tài khoản được tạo là người thuê', 'Server has no owner accounts yet; created as renter'), 'error')
    else toast(t('Tạo tài khoản thành công!', 'Account created!'))
    nav(homeOf(r.user), { replace: true })
  }

  return (
    <Shell car="fortuner" title={t('Tạo tài khoản', 'Create account')} subtitle={t('Đăng ký miễn phí và nhận mã giảm giá cho lần thuê đầu tiên.', 'Sign up free and get a promo for your first rental.')} footer={<>{t('Đã có tài khoản?', 'Already have an account?')} <Link to="/login" className="font-bold text-primary hover:underline">{t('Đăng nhập', 'Log in')}</Link></>}>
      <form onSubmit={submit} className="space-y-4" noValidate>
        <div className="grid grid-cols-2 gap-2" role="radiogroup" aria-label={t('Bạn muốn', 'I want to')}>
          {[['user', t('Tôi muốn thuê xe', 'I want to rent')], ['owner', t('Tôi cho thuê xe', 'I own a car')]].map(([k, label]) => (
            <button type="button" key={k} role="radio" aria-checked={f.role === k} onClick={() => setF((s) => ({ ...s, role: k }))} className={cx('cursor-pointer rounded-2xl border-2 px-3 py-3 text-sm font-semibold', f.role === k ? 'border-primary text-primary' : 'border-line text-muted')}>{label}</button>
          ))}
        </div>
        <Input label={t('Họ và tên', 'Full name')} icon={User} value={f.name} onChange={set('name')} error={err.name} autoComplete="name" />
        <div className="grid gap-4 sm:grid-cols-2">
          <Input label="Email" icon={Mail} type="email" value={f.email} onChange={set('email')} error={err.email} autoComplete="email" />
          <Input label={t('Số điện thoại', 'Phone')} icon={Phone} value={f.phone} onChange={set('phone')} error={err.phone} autoComplete="tel" />
        </div>
        <PasswordInput label={t('Mật khẩu', 'Password')} value={f.password} onChange={set('password')} error={err.password} autoComplete="new-password" />
        <PasswordInput label={t('Nhập lại mật khẩu', 'Confirm password')} value={f.confirm} onChange={set('confirm')} error={err.confirm} autoComplete="new-password" />
        <Button type="submit" size="lg" className="w-full">{t('Đăng ký', 'Sign up')}</Button>
      </form>
    </Shell>
  )
}
