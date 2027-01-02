import { useEffect, useState } from 'react'
import { Library, Clock, AlertCircle, RefreshCw } from 'lucide-react'
import api from '../lib/api'
import MetricCard from '../components/dashboard/MetricCard'
import ResurfaceFeed from '../components/dashboard/ResurfaceFeed'
import { useUiStore } from '../stores/uiStore'

export default function Dashboard() {
  const [analytics, setAnalytics] = useState(null)
  const [resurfaceItems, setResurfaceItems] = useState([])
  const [digest, setDigest] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const lastSavedAt = useUiStore((s) => s.lastSavedAt)

  function loadData() {
    setLoading(true)
    setError(null)
    Promise.all([
      api.get('/vault/analytics'),
      api.get('/vault/resurface', { params: { limit: 6 } }),
      api.get('/vault/digest/today'),
    ])
      .then(([analyticsRes, resurfaceRes, digestRes]) => {
        setAnalytics(analyticsRes.data.data)
        setResurfaceItems(resurfaceRes.data.data ?? [])
        setDigest(digestRes.data.data ?? null)
      })
      .catch(() => {
        setError('Failed to load dashboard data. Please check your connection and try again.')
      })
      .finally(() => setLoading(false))
  }

  useEffect(() => { loadData() }, [lastSavedAt])

  if (loading) {
    return (
      <div className="space-y-8 animate-pulse">
        <div className="h-7 bg-slate-200 rounded w-32" />
        <div className="grid grid-cols-2 gap-4">
          <div className="h-24 bg-slate-100 rounded-xl" />
          <div className="h-24 bg-slate-100 rounded-xl" />
        </div>
      </div>
    )
  }

  if (error) {
    return (
      <div className="flex flex-col items-center justify-center py-20 text-center">
        <AlertCircle className="w-10 h-10 text-red-400 mb-4" />
        <p className="text-slate-700 font-medium mb-1">Something went wrong</p>
        <p className="text-sm text-slate-500 mb-5">{error}</p>
        <button onClick={loadData} className="inline-flex items-center gap-2 text-sm font-semibold text-teal-600 border border-teal-300 px-4 py-2 rounded-lg">
          <RefreshCw className="w-4 h-4" /> Try again
        </button>
      </div>
    )
  }

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-2xl font-semibold text-slate-900">Dashboard</h1>
        <p className="text-sm text-slate-500 mt-1">What you saved, and what is worth opening again.</p>
      </div>

      <div className="grid grid-cols-2 gap-4 max-w-xl">
        <MetricCard label="Saved items" value={analytics?.totalItems ?? 0} icon={Library} />
        <MetricCard label="Ready to revisit" value={resurfaceItems.length} icon={Clock} />
      </div>

      {digest?.items?.length > 0 && (
        <div>
          <h2 className="text-sm font-medium text-slate-700 mb-3">Today's digest</h2>
          <ul className="bg-white border border-slate-200 rounded-xl divide-y divide-slate-100">
            {digest.items.map((entry) => (
              <li key={entry.item.id} className="px-4 py-3">
                <a href={entry.item.url} target="_blank" rel="noreferrer" className="text-sm font-medium text-slate-900 hover:text-teal-700">
                  {entry.item.title || entry.item.url}
                </a>
                {entry.category && <p className="text-xs text-slate-500 mt-0.5">{entry.category}</p>}
              </li>
            ))}
          </ul>
        </div>
      )}

      <div>
        <h2 className="text-sm font-medium text-slate-700 mb-3">Worth another look</h2>
        <ResurfaceFeed items={resurfaceItems} />
      </div>
    </div>
  )
}
