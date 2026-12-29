import CandidateDashboard from './CandidateDashboard'
import RecruiterDashboard from './RecruiterDashboard'
import AdminDashboard from './AdminDashboard'
import {Link} from 'react-router-dom'
import {BriefcaseBusiness, Users, CalendarDays, Building2, FileText, ArrowUpRight, RefreshCw} from 'lucide-react'
import {BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer} from 'recharts'
import {get, statuses} from '../services/hrms'
import {Result, Status, Panel} from '../components/UI'
import {useLoad} from '../components/useLoad'
import {menus} from '../layouts/menus'

async function load(role) {
  const data = {cards: [], applications: []}
  const card = (label, count, icon) => data.cards.push({label,count,icon})
  if (role === 'RECRUITER' || role === 'ADMIN') {
    const jobs = await get('/jobs')
    data.applications = (await Promise.all(jobs.map(j => get(`/applications/job/${j.id}`)))).flat()
    card('Total jobs', jobs.length, 'jobs')
    card('Published jobs', jobs.filter(j => j.status === 'PUBLISHED').length, 'jobs')
    card('Applications', data.applications.length, 'people')
    card('Selected', data.applications.filter(a => a.status === 'SELECTED').length, 'files')
    if (role === 'ADMIN') {
      const [users, employees, departments] = await Promise.all(['/admin/users','/employees','/departments'].map(get))
      card('Users', users.length, 'people'); card('Employees', employees.length, 'people'); card('Departments', departments.length, 'building')
    }
  } else if (role === 'CANDIDATE') {
    const [jobs, applications] = await Promise.all([get('/jobs/published'),get('/applications')])
    data.applications = applications
    card('Open jobs', jobs.length, 'jobs'); card('My applications', applications.length, 'files')
    card('Interview stage', applications.filter(a => a.status === 'INTERVIEW').length, 'calendar')
    card('Selected', applications.filter(a => a.status === 'SELECTED').length, 'people')
  } else {
    const interviews = await get('/interviews/me')
    card('Assigned interviews', interviews.length, 'calendar')
    card('Scheduled', interviews.filter(i => ['SCHEDULED','RESCHEDULED'].includes(i.status)).length, 'calendar')
    card('Completed', interviews.filter(i => i.status === 'COMPLETED').length, 'files')
  }
  return data
}
const icons = {jobs:BriefcaseBusiness,people:Users,calendar:CalendarDays,building:Building2,files:FileText}
export default function Overview({user}) {
  return user.role === 'ADMIN' ? <AdminDashboard/> : user.role === 'RECRUITER' ? <RecruiterDashboard user={user}/> : user.role === 'CANDIDATE' ? <CandidateDashboard user={user}/> : <RoleOverview user={user}/>
}
function RoleOverview({user}) {
  const state = useLoad(() => load(user.role), [user.role])
  return <div className="space-y-6">
    <section className="rounded-2xl bg-midnight text-white p-7 md:p-10 flex flex-wrap items-center justify-between gap-5">
      <div><p className="text-soft-gold text-xs uppercase tracking-widest">{user.role} workspace</p><h2 className="text-3xl font-bold mt-3">Welcome, {user.name}</h2><p className="text-soft-gold mt-2">Connecting talent with opportunity.</p></div>
      <button onClick={state.reload} className="flex items-center gap-2 border border-soft-gold rounded-lg px-4 py-2"><RefreshCw size={16}/> Refresh</button>
    </section>
    <Result state={state}>{data => <>
      <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-4">{data.cards.map(c => {const Icon=icons[c.icon];return <article key={c.label} className="bg-white border border-border rounded-xl p-5"><div className="bg-soft-gold text-midnight rounded-lg p-3 w-fit"><Icon size={21}/></div><p className="text-muted text-sm mt-4">{c.label}</p><p className="text-4xl font-bold text-midnight mt-2">{c.count}</p></article>})}</div>
      {user.role !== 'INTERVIEWER' && <div className="grid lg:grid-cols-2 gap-5">
        <Panel title="Application status distribution"><p className="text-sm text-muted">Current status counts, not historical conversion rates.</p><div className="h-72 min-w-0"><ResponsiveContainer width="100%" height="100%"><BarChart data={statuses.map(status=>({status,count:data.applications.filter(a=>a.status===status).length}))} layout="vertical" margin={{left:15,right:15}}><CartesianGrid strokeDasharray="3 3" horizontal={false}/><XAxis type="number" allowDecimals={false}/><YAxis type="category" dataKey="status" width={100} tick={{fontSize:10}}/><Tooltip/><Bar dataKey="count" fill="#B08A50" radius={[0,5,5,0]}/></BarChart></ResponsiveContainer></div></Panel>
        <Panel title="Recent applications">{data.applications.length ? <div className="overflow-x-auto"><table className="w-full text-sm text-left"><thead className="bg-ivory text-muted"><tr><th className="p-3">{user.role==='CANDIDATE'?'Job':'Candidate'}</th><th className="p-3">Status</th></tr></thead><tbody>{[...data.applications].sort((a,b)=>String(b.appliedAt||'').localeCompare(String(a.appliedAt||''))).slice(0,6).map(a=><tr key={a.applicationId} className="border-b border-border"><td className="p-3 font-medium">{a.candidateName||a.jobTitle}<p className="text-xs text-muted">{a.appliedAt?.slice(0,10)}</p></td><td className="p-3"><Status value={a.status}/></td></tr>)}</tbody></table></div>:<p className="text-muted">No applications yet.</p>}</Panel>
      </div>}
    </>}</Result>
    <h2 className="text-xl font-bold text-midnight">Quick access</h2><div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-4">{menus[user.role].slice(1).map(n=><Link key={n} to={`/dashboard/${n.toLowerCase()}`} className="bg-white border border-border rounded-xl p-5 flex items-center justify-between font-semibold text-midnight hover:border-champagne">{n}<ArrowUpRight size={18}/></Link>)}</div>
  </div>
}
