import { useEffect, useState } from 'react'
import { useI18n } from '@/context/I18nContext'
import { isDemoMode } from '@/services/http'

// true khi web đang chạy chế độ demo (không có backend)
export function useDemoMode() {
  const [demo, setDemo] = useState(false)
  useEffect(() => {
    isDemoMode().then(setDemo)
  }, [])
  return demo
}

// Dải thông báo ở đầu trang khi web chạy chế độ demo
export default function DemoBadge() {
  const { t } = useI18n()
  const demo = useDemoMode()
  if (!demo) return null

  const reset = async () => {
    const { resetDemo } = await import('@/services/demo')
    resetDemo()
    localStorage.removeItem('rc_local_v1')
    window.location.assign('/')
  }

  return (
    <div className="flex items-center justify-center gap-2 border-b border-line bg-surface2 px-4 py-1.5 text-center text-xs text-muted">
      <span className="size-2 shrink-0 rounded-full bg-amber-500" />
      <span>{t('Bản demo: chưa kết nối backend, dữ liệu mẫu lưu trong trình duyệt của bạn.', 'Demo: no backend connected, sample data is saved in your browser.')}</span>
      <button type="button" onClick={reset} className="cursor-pointer font-semibold text-primary hover:underline">
        {t('Đặt lại', 'Reset')}
      </button>
    </div>
  )
}
