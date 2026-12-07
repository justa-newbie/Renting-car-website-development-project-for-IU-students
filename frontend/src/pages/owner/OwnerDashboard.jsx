import { Link } from 'react-router-dom'
import { CalendarCheck, CarFront, Clock, Plus, Wallet } from 'lucide-react'
import Button from '@/components/ui/Button'
import { Empty } from '@/components/ui/misc'
import { BookingBadge } from '@/components/StatusBadges'
import { Card, PageHead, StatCard } from '@/components/admin/parts'
import { useDocTitle } from '@/components/Guards'
import { useAuth } from '@/context/AuthContext'
import { useI18n } from '@/context/I18nContext'
import { useStore } from '@/context/StoreContext'
import { fmtDate, money, moneyShort } from '@/lib/format'

export default function OwnerDashboard() {
  const { t, lang } = useI18n()
  const { user } = useAuth()
  const { cars, bookings, getCar, ownerApiError } = useStore()
  useDocTitle(t('Trang chủ xe', 'Owner dashboard'))

  const mine = cars.filter((c) => c.ownerId === user.id)
  const orders = bookings.filter((b) => mine.some((c) => c.id === b.carId))
  const total = orders.filter((b) => !['cancelled', 'pending'].includes(b.status)).reduce((s, b) => s + b.total, 0)
  const waiting = mine.filter((c) => c.status === 'pending').length
  const recent = [...orders].sort((a, b) => b.createdAt.localeCompare(a.createdAt) || b.code.localeCompare(a.code)).slice(0, 6)

  return (
    <div>
      <PageHead
        title={`${t('Xin chào', 'Hello')}, ${user.name}`}
        subtitle={t('Theo dõi xe bạn cho thuê và các đơn đặt.', 'Track the cars you list and their bookings.')}
        action={<Button as={Link} to="/owner/cars" size="sm"><Plus className="size-4" />{t('Đăng xe', 'List a car')}</Button>}
      />
      {ownerApiError && <p className="mb-4 rounded-2xl bg-amber-500/15 p-4 text-sm font-medium">{t('Máy chủ chưa có chức năng chủ xe nên chưa tải được xe và đơn của bạn.', 'The server has no owner features yet, so your cars and bookings could not load.')}</p>}
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard icon={CarFront} tone="green" label={t('Xe của tôi', 'My cars')} value={mine.length} />
        <StatCard icon={Clock} tone="amber" label={t('Xe chờ admin duyệt', 'Cars awaiting approval')} value={waiting} />
        <StatCard icon={CalendarCheck} tone="blue" label={t('Đơn chờ xác nhận', 'Bookings to confirm')} value={orders.filter((b) => b.status === 'pending').length} />
        <StatCard icon={Wallet} label={t('Tổng tiền các đơn đã nhận', 'Accepted bookings value')} value={moneyShort(total)} />
      </div>

      <Card className="mt-6" title={t('Đơn gần đây', 'Recent bookings')} action={<Link to="/owner/bookings" className="text-sm font-bold text-primary hover:underline">{t('Xem tất cả', 'View all')}</Link>}>
        {recent.length === 0 ? <Empty title={t('Chưa có đơn nào', 'No bookings yet')} /> : (
          <ul className="space-y-2">
            {recent.map((b) => {
              const c = getCar(b.carId)
              return (
                <li key={b.id} className="flex items-center justify-between gap-3 rounded-2xl border border-line px-4 py-3 text-sm">
                  <span><b className="text-primary">{b.code}</b> · {c ? `${c.brand} ${c.model}` : '—'} · {b.contact.name}<br /><span className="text-xs text-muted">{fmtDate(b.from, lang)} → {fmtDate(b.to, lang)} · {money(b.total)}</span></span>
                  <BookingBadge value={b.status} />
                </li>
              )
            })}
          </ul>
        )}
      </Card>
    </div>
  )
}
