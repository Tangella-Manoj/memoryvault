import { useNavigate } from 'react-router-dom'
import { useEffect, useState } from 'react'
import { useAuthStore } from '../stores/authStore'
import api from '../lib/api'

let restoreInFlight = null

function restoreSession(refreshToken) {
  if (!restoreInFlight) {
    restoreInFlight = api
      .post('/auth/refresh', { refreshToken })
      .then((res) => {
        const data = res.data?.data
        if (!data) {
          throw new Error('No token returned in refresh response')
        }
        useAuthStore.getState().login(data)
        return data
      })
      .finally(() => {
        restoreInFlight = null
      })
  }
  return restoreInFlight
}

export function useAuthGuard() {
  const { accessToken, refreshToken, logout } = useAuthStore()
  const [isRestoring, setIsRestoring] = useState(!accessToken && !!refreshToken)
  const navigate = useNavigate()

  useEffect(() => {
    if (!accessToken && !refreshToken) {
      navigate('/login', { replace: true })
      return
    }

    if (!accessToken && refreshToken) {
      let cancelled = false
      restoreSession(refreshToken)
        .catch(() => {
          if (!cancelled) {
            logout()
            navigate('/login', { replace: true })
          }
        })
        .finally(() => {
          if (!cancelled) {
            setIsRestoring(false)
          }
        })

      return () => {
        cancelled = true
      }
    }

    setIsRestoring(false)
  }, [accessToken, refreshToken, logout, navigate])

  return {
    isAuthenticated: !!accessToken,
    isRestoring,
  }
}
