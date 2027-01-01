import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { Mail, PlaySquare, Download, Smartphone, Copy, Check, RefreshCw } from 'lucide-react'
import toast from 'react-hot-toast'
import api from '../lib/api'

export default function Plugins() {
  const [profile, setProfile] = useState(null)
  const [ytStatus, setYtStatus] = useState(null)
  const [copied, setCopied] = useState(false)
  const [ytUrl, setYtUrl] = useState('')
  const [saving, setSaving] = useState(false)
  const [connecting, setConnecting] = useState(false)
  const [syncing, setSyncing] = useState(false)

  function loadYouTubeStatus() {
    api.get('/integrations/youtube/status')
      .then((res) => setYtStatus(res.data?.data ?? null))
      .catch(() => setYtStatus(null))
  }

  useEffect(() => {
    api.get('/users/me').then((res) => setProfile(res.data?.data ?? null)).catch(() => {})
    loadYouTubeStatus()

    const ytParam = new URLSearchParams(window.location.search).get('youtube')
    if (ytParam === 'connected') {
      toast.success('YouTube connected')
      api.post('/integrations/youtube/sync')
        .then((res) => toast.success(`Imported ${res.data?.data?.itemsCreated ?? 0} video(s)`))
        .catch(() => {})
        .finally(loadYouTubeStatus)
    } else if (ytParam === 'error') {
      toast.error('Could not connect YouTube')
    }
  }, [])

  function copyEmail() {
    if (!profile?.vaultEmail) return
    navigator.clipboard.writeText(profile.vaultEmail)
    setCopied(true)
    toast.success('Copied vault email')
    setTimeout(() => setCopied(false), 2000)
  }

  async function saveYouTube(e) {
    e.preventDefault()
    if (!ytUrl.trim()) return
    setSaving(true)
    try {
      await api.post('/vault/save', { url: ytUrl.trim(), source: 'YOUTUBE' })
      toast.success('Saved to vault')
      setYtUrl('')
    } catch (err) {
      toast.error(err.response?.data?.message || 'Could not save that link')
    } finally {
      setSaving(false)
    }
  }

  async function connectYouTube() {
    setConnecting(true)
    try {
      const res = await api.get('/integrations/youtube/connect', { params: { returnPath: '/plugins' } })
      if (res.data?.data?.authorizationUrl) {
        window.location.href = res.data.data.authorizationUrl
      }
    } catch (err) {
      toast.error(err.response?.data?.message || 'YouTube is not configured on this server')
    } finally {
      setConnecting(false)
    }
  }

  async function syncYouTube() {
    setSyncing(true)
    try {
      const res = await api.post('/integrations/youtube/sync')
      toast.success(`Imported ${res.data?.data?.itemsCreated ?? 0} video(s)`)
      loadYouTubeStatus()
    } catch (err) {
      toast.error(err.response?.data?.message || 'Sync failed')
    } finally {
      setSyncing(false)
    }
  }

  return (
    <div className="space-y-6 max-w-3xl">
      <div>
        <h1 className="text-2xl font-semibold text-slate-900">Connectors</h1>
        <p className="text-sm text-slate-500 mt-1">These are the capture channels that actually write into your vault.</p>
      </div>

      <section className="bg-white border border-slate-200 rounded-xl p-5 space-y-3">
        <div className="flex items-center gap-2">
          <PlaySquare className="w-4 h-4 text-red-600" />
          <h2 className="font-semibold text-slate-900">YouTube</h2>
        </div>
        <p className="text-sm text-slate-600">
          Paste a video URL, or connect your account to import liked videos and Watch Later.
        </p>
        <form onSubmit={saveYouTube} className="flex flex-col sm:flex-row gap-2">
          <input
            type="url"
            value={ytUrl}
            onChange={(e) => setYtUrl(e.target.value)}
            placeholder="https://www.youtube.com/watch?v=..."
            className="flex-1 border border-slate-300 rounded-lg px-3 py-2 text-sm"
          />
          <button type="submit" disabled={saving || !ytUrl.trim()} className="px-4 py-2 rounded-lg text-sm font-semibold bg-teal-600 text-white disabled:opacity-50">
            {saving ? 'Saving…' : 'Save video'}
          </button>
        </form>
        <div className="flex flex-wrap items-center gap-2 pt-1">
          {ytStatus?.connected ? (
            <>
              <span className="text-xs text-emerald-700 bg-emerald-50 border border-emerald-200 rounded-full px-2 py-1">Connected</span>
              <button onClick={syncYouTube} disabled={syncing} className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-700 border border-slate-300 rounded-lg px-3 py-1.5">
                <RefreshCw className={`w-3.5 h-3.5 ${syncing ? 'animate-spin' : ''}`} />
                {syncing ? 'Syncing…' : 'Sync now'}
              </button>
            </>
          ) : (
            <button onClick={connectYouTube} disabled={connecting} className="text-sm font-medium border border-slate-300 rounded-lg px-3 py-1.5">
              {connecting ? 'Connecting…' : 'Connect YouTube'}
            </button>
          )}
        </div>
      </section>

      <section className="bg-white border border-slate-200 rounded-xl p-5 space-y-3">
        <div className="flex items-center gap-2">
          <Mail className="w-4 h-4 text-teal-600" />
          <h2 className="font-semibold text-slate-900">Email to vault</h2>
        </div>
        <p className="text-sm text-slate-600">Forward a message to this address. URLs in the body are saved automatically when inbound mail is enabled on the server.</p>
        <div className="flex items-center gap-2">
          <code className="flex-1 bg-slate-50 border border-slate-200 rounded-lg px-3 py-2 text-sm font-mono truncate">
            {profile?.vaultEmail || 'Loading…'}
          </code>
          <button onClick={copyEmail} className="inline-flex items-center gap-1.5 px-3 py-2 rounded-lg text-sm border border-slate-300">
            {copied ? <Check className="w-4 h-4" /> : <Copy className="w-4 h-4" />}
            Copy
          </button>
        </div>
      </section>

      <section className="bg-white border border-slate-200 rounded-xl p-5 space-y-2">
        <div className="flex items-center gap-2">
          <Download className="w-4 h-4 text-teal-600" />
          <h2 className="font-semibold text-slate-900">Chrome extension</h2>
        </div>
        <p className="text-sm text-slate-600">Save the current page, capture a selection, and see matching vault items while you search.</p>
        <Link to="/extension" className="inline-block text-sm font-semibold text-teal-700 hover:underline">Install guide</Link>
      </section>

      <section className="bg-white border border-slate-200 rounded-xl p-5 space-y-2">
        <div className="flex items-center gap-2">
          <Smartphone className="w-4 h-4 text-teal-600" />
          <h2 className="font-semibold text-slate-900">Mobile share</h2>
        </div>
        <p className="text-sm text-slate-600">Add MemoryVault to your home screen, then share a link from another app. You can also open the share page directly to test it.</p>
        <Link to="/share-target?url=https://example.com" className="inline-block text-sm font-semibold text-teal-700 hover:underline">Test share target</Link>
      </section>
    </div>
  )
}
