import { Link, useNavigate } from 'react-router-dom'
import { Brain, LayoutDashboard, Library, Sparkles, BarChart3, User, LogOut, Puzzle, Plus } from 'lucide-react'
import { useAuthStore } from '../../stores/authStore'
import { useUiStore } from '../../stores/uiStore'

const navItems = [
  { to: '/dashboard', label: 'Dashboard', icon: LayoutDashboard },
  { to: '/vault', label: 'Vault', icon: Library },
  { to: '/rediscovery', label: 'Rediscovery', icon: Sparkles },
  { to: '/analytics', label: 'Analytics', icon: BarChart3 },
  { to: '/plugins', label: 'Connectors', icon: Puzzle },
  { to: '/profile', label: 'Profile', icon: User },
]

export default function Navbar() {
  const user = useAuthStore((s) => s.user)
  const logout = useAuthStore((s) => s.logout)
  const openSaveModal = useUiStore((s) => s.openSaveModal)
  const navigate = useNavigate()

  function handleLogout() {
    logout()
    navigate('/login')
  }

  return (
    <nav className="border-b border-slate-200 bg-white">
      <div className="max-w-6xl mx-auto px-4 sm:px-6 py-3 flex flex-wrap items-center justify-between gap-3">
        <Link to="/dashboard" className="flex items-center gap-2 font-semibold text-slate-900">
          <Brain className="w-5 h-5 text-teal-600" />
          MemoryVault
        </Link>

        <div className="flex items-center gap-1 overflow-x-auto">
          {navItems.map(({ to, label, icon: Icon }) => (
            <Link
              key={to}
              to={to}
              className="flex items-center gap-1.5 px-2.5 py-2 rounded-md text-sm text-slate-600 hover:bg-slate-100 hover:text-slate-900 whitespace-nowrap"
            >
              <Icon className="w-4 h-4" />
              <span className="hidden md:inline">{label}</span>
            </Link>
          ))}
        </div>

        <div className="flex items-center gap-2">
          <button
            onClick={openSaveModal}
            className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold text-white bg-teal-600 hover:bg-teal-700"
          >
            <Plus className="w-3.5 h-3.5" />
            Save
          </button>
          <span className="hidden sm:inline text-sm text-slate-500">{user?.displayName}</span>
          <button onClick={handleLogout} className="flex items-center gap-1.5 px-2 py-2 rounded-md text-sm text-slate-600 hover:bg-slate-100">
            <LogOut className="w-4 h-4" />
            <span className="hidden sm:inline">Log out</span>
          </button>
        </div>
      </div>
    </nav>
  )
}
