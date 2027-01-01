import { Link } from 'react-router-dom'
import { Brain, Search, Bookmark, Mail, Smartphone, PlaySquare, ArrowRight, Download } from 'lucide-react'
import { useAuthStore } from '../stores/authStore'

const CHANNELS = [
  { icon: Bookmark, title: 'Save from the web app', body: 'Paste a URL. MemoryVault fetches the title, summary, and tags in the background.' },
  { icon: Download, title: 'Chrome extension', body: 'Save the current page or a text selection, and see matching vault items on search engines.' },
  { icon: PlaySquare, title: 'YouTube sync', body: 'Connect YouTube to import liked videos and Watch Later. Manual paste works without OAuth.' },
  { icon: Mail, title: 'Email to vault', body: 'Forward a message to your personal vault address. Every real URL in the body is saved.' },
  { icon: Smartphone, title: 'Mobile share target', body: 'Install the PWA, then share a link from another app into MemoryVault.' },
  { icon: Search, title: 'Search by meaning', body: 'Find a saved item by topic or wording, even when you do not remember the exact title.' },
]

export default function Landing() {
  const accessToken = useAuthStore((s) => s.accessToken)

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900">
      <header className="sticky top-0 z-40 bg-white/90 backdrop-blur border-b border-slate-200">
        <div className="max-w-5xl mx-auto px-4 sm:px-6 h-16 flex items-center justify-between">
          <Link to="/" className="flex items-center gap-2 font-semibold">
            <Brain className="w-5 h-5 text-teal-600" />
            MemoryVault
          </Link>
          <div className="flex items-center gap-2">
            <Link to="/extension" className="hidden sm:inline text-sm text-slate-600 hover:text-slate-900 px-3 py-1.5">
              Extension
            </Link>
            {accessToken ? (
              <Link to="/dashboard" className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg text-sm font-medium bg-teal-600 text-white hover:bg-teal-700">
                Open vault <ArrowRight className="w-4 h-4" />
              </Link>
            ) : (
              <>
                <Link to="/login" className="px-3 py-1.5 text-sm text-slate-700 hover:bg-slate-100 rounded-lg">Sign in</Link>
                <Link to="/register" className="px-4 py-2 text-sm font-medium bg-teal-600 text-white rounded-lg hover:bg-teal-700">
                  Create account
                </Link>
              </>
            )}
          </div>
        </div>
      </header>

      <section className="max-w-3xl mx-auto px-4 sm:px-6 pt-16 pb-12 text-center">
        <h1 className="text-3xl sm:text-5xl font-semibold tracking-tight text-slate-900">
          Save links once. Find them when you need them.
        </h1>
        <p className="mt-5 text-base sm:text-lg text-slate-600 leading-relaxed">
          MemoryVault is a personal vault for articles, videos, and threads. Save a URL, let the backend enrich it,
          then search, rediscover, and ask questions against what you actually saved.
        </p>
        <div className="mt-8 flex flex-wrap items-center justify-center gap-3">
          <Link to={accessToken ? '/dashboard' : '/register'} className="inline-flex items-center gap-2 px-5 py-2.5 rounded-lg text-sm font-semibold bg-teal-600 text-white hover:bg-teal-700">
            {accessToken ? 'Go to dashboard' : 'Start saving'} <ArrowRight className="w-4 h-4" />
          </Link>
          <Link to="/extension" className="inline-flex items-center gap-2 px-5 py-2.5 rounded-lg text-sm font-semibold border border-slate-300 bg-white hover:bg-slate-50">
            Chrome extension
          </Link>
        </div>
      </section>

      <section className="max-w-5xl mx-auto px-4 sm:px-6 pb-16">
        <h2 className="text-lg font-semibold text-slate-900 mb-4">How items get into the vault</h2>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {CHANNELS.map(({ icon: Icon, title, body }) => (
            <div key={title} className="bg-white border border-slate-200 rounded-xl p-5">
              <Icon className="w-5 h-5 text-teal-600 mb-3" />
              <h3 className="font-medium text-slate-900">{title}</h3>
              <p className="text-sm text-slate-600 mt-1.5 leading-relaxed">{body}</p>
            </div>
          ))}
        </div>
      </section>

      <section className="border-t border-slate-200 bg-white">
        <div className="max-w-5xl mx-auto px-4 sm:px-6 py-10 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
          <div>
            <p className="font-medium text-slate-900">Spring Boot API, JWT auth, async enrichment, hybrid search.</p>
            <p className="text-sm text-slate-500 mt-1">Built as a Java backend portfolio project.</p>
          </div>
          <a
            href="https://github.com/Tangella-Manoj/memoryvault"
            target="_blank"
            rel="noreferrer"
            className="text-sm font-semibold text-teal-700 hover:underline"
          >
            View the source
          </a>
        </div>
      </section>
    </div>
  )
}
