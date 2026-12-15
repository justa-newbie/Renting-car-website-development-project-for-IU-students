import { useEffect, useState } from 'react'
import { isDemoMode } from '@/services/http'

// true khi web đang chạy chế độ demo (không có backend)
export function useDemoMode() {
  const [demo, setDemo] = useState(false)
  useEffect(() => {
    isDemoMode().then(setDemo)
  }, [])
  return demo
}
