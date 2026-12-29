import {Link} from 'react-router-dom'
import {BriefcaseBusiness, Users, CalendarDays, UserCheck, ArrowUpRight, RefreshCw} from 'lucide-react'
import {get} from '../services/hrms'
import {Result, Panel, btn} from '../components/UI'
import {useLoad} from '../components/useLoad'

async function loadRecruitment(){
  const jobs=await get('/jobs')
  const groups=await Promise.all(jobs.map(async job=>({job,applications:await get(`/applications/job/${job.id}`)})))
  return {jobs,groups,applications:groups.flatMap(g=>g.applications)}
}
export default function RecruiterDashboard({user}){
  const state=useLoad(loadRecruitment,[])
  return <div className="space-y-6">
    <header className="rounded-2xl bg-midnight text-white p-7 md:p-9 flex flex-wrap items-center justify-between gap-5">
      <div><p className="text-xs tracking-widest uppercase text-soft-gold">Recruitment workspace</p><h1 className="text-3xl font-bold mt-2">Welcome, {user.name}</h1><p className="text-soft-gold mt-2">Manage your hiring activity from one place.</p></div>
      <Link to="/dashboard/jobs" className="bg-white text-midnight rounded-lg px-4 py-3 font-semibold text-sm flex items-center gap-2">Manage jobs <ArrowUpRight size={16}/></Link>
    </header>
    <div className="flex items-center justify-between"><h2 className="text-xl font-bold text-midnight">Hiring overview</h2><button className="flex items-center gap-2 text-sm text-midnight" onClick={state.reload}><RefreshCw size={16}/> Refresh</button></div>
    <Result state={state}>{({jobs,groups,applications})=>{
      const count=s=>applications.filter(a=>a.status===s).length
      const cards=[['Published jobs',jobs.filter(j=>j.status==='PUBLISHED').length,BriefcaseBusiness],['Applications',applications.length,Users],['Shortlisted',count('SHORTLISTED'),UserCheck],['Interview stage',count('INTERVIEW'),CalendarDays]]
      const stages=['APPLIED','SHORTLISTED','INTERVIEW','SELECTED','HIRED','REJECTED','WITHDRAWN']
      const max=Math.max(1,...groups.map(g=>g.applications.length))
      return <><div className="grid sm:grid-cols-2 xl:grid-cols-4 gap-4">{cards.map(([label,value,Icon])=><article key={label} className="hr-panel bg-white border border-border rounded-2xl p-5"><div className="rounded-xl bg-soft-gold text-midnight p-3 w-fit"><Icon size={22}/></div><p className="text-sm text-muted mt-4">{label}</p><p className="text-4xl font-bold text-midnight mt-2">{value}</p></article>)}</div>
      <div className="grid lg:grid-cols-2 gap-5"><Panel title="Hiring progress"><p className="text-sm text-muted">Current application stages, not historical conversion rates.</p>{stages.map(s=><div key={s} className="space-y-1.5"><div className="flex justify-between text-sm"><span className="capitalize">{s.toLowerCase()}</span><strong>{count(s)}</strong></div><div className="h-2.5 bg-ivory rounded-full overflow-hidden"><div className={`h-full rounded-full ${s==='HIRED'?'bg-green-700':s==='REJECTED'?'bg-red-400':'bg-midnight-light'}`} style={{width:`${applications.length?count(s)/applications.length*100:0}%`}}/></div></div>)}<Link className={btn+' inline-flex items-center gap-2'} to="/dashboard/pipeline">Open pipeline <ArrowUpRight size={16}/></Link></Panel>
      <Panel title="Applications by job"><p className="text-sm text-muted">Select a job to review its hiring pipeline.</p>{groups.length? <div className="space-y-4 max-h-96 overflow-y-auto">{[...groups].sort((a,b)=>b.applications.length-a.applications.length).map(g=><Link key={g.job.id} to={`/dashboard/pipeline?job=${g.job.id}`} className="block rounded-lg p-2 hover:bg-ivory"><div className="flex justify-between gap-3 text-sm"><span className="font-medium break-words">{g.job.title}</span><strong>{g.applications.length}</strong></div><div className="mt-2 h-2 bg-ivory rounded-full overflow-hidden"><div className="h-full bg-champagne rounded-full" style={{width:`${g.applications.length/max*100}%`}}/></div></Link>)}</div>:<p className="text-sm text-muted py-8">No jobs yet. Create a job to begin recruiting.</p>}</Panel></div></>
    }}</Result>
    <div className="grid sm:grid-cols-3 gap-4">{[['Candidates','candidates'],['Interviews','interviews'],['Offers','offers']].map(([label,path])=><Link key={path} to={`/dashboard/${path}`} className="hr-panel bg-white border border-border rounded-xl p-5 flex justify-between font-semibold text-midnight hover:border-champagne">{label}<ArrowUpRight size={18}/></Link>)}</div>
  </div>
}
