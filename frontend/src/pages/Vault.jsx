import { useEffect, useState, useCallback } from 'react'
import { Search, AlertCircle, RefreshCw } from 'lucide-react'
import api from '../lib/api'
import ItemCard from '../components/vault/ItemCard'
import VaultFilters from '../components/vault/VaultFilters'
import { useSearch } from '../hooks/useSearch'
import { useUiStore } from '../stores/uiStore'

export default function Vault() {
  const [page, setPage] = useState(0)
  const [paged, setPaged] = useState(null)
  const [contentType, setContentType] = useState('')
  const [query, setQuery] = useState('')
  const [listError, setListError] = useState(null)
  const [askAnswer, setAskAnswer] = useState(null)
  const [asking, setAsking] = useState(false)
  const { results: searchResults, loading: searching, error: searchError, search } = useSearch()
  const lastSavedAt = useUiStore((s) => s.lastSavedAt)

  const loadVault = useCallback(() => {
    setListError(null)
    api
      .get('/vault', { params: { page, size: 24 } })
      .then((res) => setPaged(res.data?.data ?? null))
      .catch(() => setListError('Failed to load vault. Please try again.'))
  }, [page])

  useEffect(() => {
    loadVault()
  }, [loadVault, lastSavedAt])

  useEffect(() => {
    const processing = (paged?.content ?? []).some((item) => item.status === 'PROCESSING')
    if (!processing) return undefined
    const timer = setInterval(loadVault, 3000)
    return () => clearInterval(timer)
  }, [paged, loadVault])

  function handleSearchSubmit(e) {
    e.preventDefault()
    setAskAnswer(null)
    search(query)
  }

  async function handleAsk(e) {
    e.preventDefault()
    if (!query.trim()) return
    setAsking(true)
    setAskAnswer(null)
    try {
      const res = await api.post('/vault/ask', { question: query.trim() })
      setAskAnswer(res.data?.data ?? null)
      search(query)
    } catch (err) {
      setAskAnswer({ answer: err.response?.data?.message || 'Could not ask the vault', sources: [] })
    } finally {
      setAsking(false)
    }
  }

  const isSearching = query.trim().length > 0 && (searchResults.length > 0 || searching || searchError)
  const items = query.trim() && searchResults.length
    ? searchResults.map((r) => r.item)
    : (paged?.content ?? []).filter((i) => !contentType || i.contentType === contentType)

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold text-slate-900">Vault</h1>
        <p className="text-sm text-slate-500 mt-1">Search saved items, or ask a question and get cited sources.</p>
      </div>

      <form onSubmit={handleSearchSubmit} className="flex flex-col sm:flex-row gap-2 max-w-2xl">
        <div className="relative flex-1">
          <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            value={query}
            onChange={(e) => {
              setQuery(e.target.value)
              if (!e.target.value.trim()) {
                setAskAnswer(null)
              }
            }}
            placeholder="Search titles, topics, or URLs"
            className="w-full border border-slate-300 rounded-md pl-9 pr-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-teal-500"
          />
        </div>
        <button type="submit" className="px-4 py-2 rounded-md text-sm font-semibold bg-slate-900 text-white">Search</button>
        <button type="button" onClick={handleAsk} disabled={asking || !query.trim()} className="px-4 py-2 rounded-md text-sm font-semibold bg-teal-600 text-white disabled:opacity-50">
          {asking ? 'Asking…' : 'Ask vault'}
        </button>
      </form>

      {askAnswer && (
        <div className="bg-white border border-slate-200 rounded-xl p-4 max-w-2xl">
          <p className="text-sm text-slate-800 whitespace-pre-wrap">{askAnswer.answer}</p>
          {askAnswer.sources?.length > 0 && (
            <ul className="mt-3 space-y-1 text-xs text-slate-500">
              {askAnswer.sources.map((source) => (
                <li key={source.id}>
                  <a href={source.url} target="_blank" rel="noreferrer" className="text-teal-700 hover:underline">{source.title}</a>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}

      {!query.trim() && (
        <VaultFilters contentType={contentType} onContentTypeChange={setContentType} />
      )}

      {searching && <p className="text-sm text-slate-500">Searching…</p>}
      {searchError && <p className="text-sm text-red-600">{searchError}</p>}

      {listError && !query.trim() && (
        <div className="flex items-center gap-3 py-6 justify-center">
          <AlertCircle className="w-5 h-5 text-red-400 shrink-0" />
          <span className="text-sm text-slate-600">{listError}</span>
          <button onClick={loadVault} className="inline-flex items-center gap-1.5 text-sm font-semibold text-teal-600">
            <RefreshCw className="w-3.5 h-3.5" /> Retry
          </button>
        </div>
      )}

      {!listError && !query.trim() && paged && paged.content.length === 0 && (
        <div className="bg-white border border-slate-200 rounded-xl p-10 text-center">
          <p className="font-medium text-slate-800">Your vault is empty</p>
          <p className="text-sm text-slate-500 mt-1">Save a link with the button in the corner. It will show up here while it is being enriched.</p>
        </div>
      )}

      {query.trim() && !searching && searchResults.length === 0 && !searchError && (
        <p className="text-sm text-slate-500">No saved items matched that search.</p>
      )}

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
        {items.map((item) => (
          <ItemCard
            key={item.id}
            item={item}
            reason={query.trim() ? searchResults.find((r) => r.item.id === item.id)?.reason : undefined}
            onDelete={(id) => {
              setPaged((prev) => prev ? { ...prev, content: prev.content.filter((it) => it.id !== id) } : prev)
            }}
          />
        ))}
      </div>

      {!query.trim() && paged && paged.totalPages > 1 && (
        <div className="flex items-center justify-center gap-3 pt-4">
          <button disabled={page === 0} onClick={() => setPage((p) => p - 1)} className="text-sm px-3 py-1.5 rounded-md border border-slate-300 disabled:opacity-40">
            Previous
          </button>
          <span className="text-sm text-slate-500">Page {page + 1} of {paged.totalPages}</span>
          <button disabled={page + 1 >= paged.totalPages} onClick={() => setPage((p) => p + 1)} className="text-sm px-3 py-1.5 rounded-md border border-slate-300 disabled:opacity-40">
            Next
          </button>
        </div>
      )}
    </div>
  )
}
