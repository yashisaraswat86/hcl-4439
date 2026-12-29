import {useState} from 'react'
import {NavLink, Outlet} from 'react-router-dom'
import {Menu, X, LogOut, LayoutDashboard, BriefcaseBusiness, Users, UserRound, CalendarDays, FileText, Building2, GitBranch, ClipboardList, MessageSquare} from 'lucide-react'
import {useAuth} from '../context/auth'
import {menus} from './menus'

const icons = {Dashboard: LayoutDashboard, Jobs: BriefcaseBusiness, Applications: ClipboardList, Interviews: CalendarDays, Offers: FileText, Profile: UserRound, Candidates: Users, Pipeline: GitBranch, Feedback: MessageSquare, Users, Employees: Users, Departments: Building2}

export default function DashboardLayout() {
  const {user, logout} = useAuth()
  const [menuOpen, setMenuOpen] = useState(false)
  const initials = user.name?.trim().split(/\s+/).slice(0, 2).map(word => word[0]).join('').toUpperCase() || 'U'
  return <div className="min-h-screen flex flex-col">
    <header className="sticky top-0 z-20 bg-midnight text-white shadow-md">
      <div className="max-w-7xl mx-auto px-4 sm:px-8">
        <div className="flex items-center justify-between gap-2 sm:gap-4 py-2 border-b border-white/10">
          <NavLink to="/dashboard" className="flex min-w-0 items-center gap-2 sm:gap-3">
            <span className="rounded-xl bg-white/10 p-2.5"><img src="/favicon.svg" alt="" className="size-6"/></span>
            <span><span className="block font-heading font-bold text-lg sm:text-xl tracking-tight">Hire<span className="text-champagne">Nexus</span></span><span className="hidden sm:block text-[10px] uppercase tracking-widest text-soft-gold">People operations</span></span>
          </NavLink>
          <div className="flex items-center gap-3">
            <span className="flex size-10 items-center justify-center rounded-full bg-soft-gold text-midnight text-sm font-bold">{initials}</span>
            <div className="hidden sm:block"><p className="text-sm font-semibold">{user.name}</p><p className="text-xs text-soft-gold capitalize">{user.role.toLowerCase()}</p></div>
            <button type="button" className="rounded-lg p-2.5 md:hidden hover:bg-white/10" aria-label={menuOpen ? "Close navigation" : "Open navigation"} aria-expanded={menuOpen} aria-controls="workspace-nav" onClick={() => setMenuOpen(v => !v)}>{menuOpen ? <X size={20}/> : <Menu size={20}/>}</button>
            <button type="button" aria-label="Sign out" title="Sign out" onClick={logout} className="rounded-lg p-2.5 hover:bg-white/10"><LogOut size={19}/></button>
          </div>
        </div>
        <nav aria-label="Workspace navigation" id="workspace-nav" className={`hr-nav ${menuOpen ? "flex" : "hidden"} flex-col gap-1 max-h-[60vh] overflow-y-auto py-2 md:flex md:flex-row md:overflow-x-auto md:py-0 md:pt-2`}>
          {menus[user.role]?.map(n => {const Icon = icons[n] || FileText; return <NavLink end key={n} onClick={() => setMenuOpen(false)} to={n === 'Dashboard' ? '/dashboard' : `/dashboard/${n.toLowerCase()}`} className={({isActive}) => `flex items-center gap-2 whitespace-nowrap px-3 py-2 text-sm font-medium border-b-2 rounded-lg md:rounded-b-none ${isActive ? 'border-champagne bg-white/10 text-white' : 'border-transparent text-soft-gold hover:bg-white/5 hover:text-white'}`}><Icon size={16}/>{n}</NavLink>})}
        </nav>
      </div>
    </header>
    <main className="w-full min-w-0 max-w-7xl mx-auto px-4 py-6 sm:px-8 md:py-6 flex-1"><Outlet/></main>
    <footer className="border-t border-border px-5 py-5 text-center text-xs text-muted">HireNexus · Connecting talent with opportunity.</footer>
  </div>
}
