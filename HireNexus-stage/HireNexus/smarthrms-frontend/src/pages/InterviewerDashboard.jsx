import {Link} from 'react-router-dom'
import {CalendarDays, Clock, CheckCircle, ClipboardList, RefreshCw} from 'lucide-react'
import {get} from '../services/hrms'
import {useLoad} from '../components/useLoad'
import {Panel, Result, Status, btn} from '../components/UI'

export default function InterviewerDashboard({user}) {
  const state=useLoad(async()=>{
    const interviews=await get('/interviews/me')
    const completed=interviews.filter(i=>i.status==='COMPLETED')
    const feedback=await Promise.all(completed.map(async i=>({item:i,rows:await get(`/interview-feedback/interview/${i.interviewId}`)})))
    return {interviews,completed,pending:feedback.filter(f=>!f.rows.length).map(f=>f.item)}
  },[user.id])
  return <div className="space-y-6">
    <section className="rounded-2xl bg-midnight text-white p-7 flex flex-wrap items-center justify-between gap-4"><div><p className="text-soft-gold text-xs uppercase tracking-widest">Interviewer workspace</p><h1 className="text-3xl font-bold mt-2">Welcome, {user.name}</h1><p className="text-soft-gold mt-2">Prepare, interview and evaluate with confidence.</p></div><button onClick={state.reload} className="flex gap-2 items-center border border-soft-gold rounded-lg px-4 py-2"><RefreshCw size={16}/>Refresh</button></section>
    <Result state={state}>{({interviews,completed,pending})=>{
      const upcoming=interviews.filter(i=>['SCHEDULED','RESCHEDULED'].includes(i.status)&&new Date(i.scheduledAt)>=new Date()).sort((a,b)=>new Date(a.scheduledAt)-new Date(b.scheduledAt))
      const cards=[['Assigned interviews',interviews.length,CalendarDays],['Upcoming interviews',upcoming.length,Clock],['Completed interviews',completed.length,CheckCircle],['Pending feedback',pending.length,ClipboardList]]
      return <><div className="grid sm:grid-cols-2 xl:grid-cols-4 gap-4">{cards.map(([label,count,Icon])=><article key={label} className="bg-white border border-border rounded-xl p-5"><Icon className="text-champagne" size={24}/><p className="text-sm text-muted mt-4">{label}</p><p className="text-3xl font-bold text-midnight mt-2">{count}</p></article>)}</div><div className="grid lg:grid-cols-2 gap-5"><Panel title="Upcoming interviews">{upcoming.length?upcoming.slice(0,5).map(i=><div key={i.interviewId} className="border-b border-border pb-4 flex flex-wrap justify-between items-center gap-3"><div><p className="font-semibold text-midnight">{i.jobTitle||`Application #${i.applicationId}`}</p><p className="text-sm text-muted">{new Date(i.scheduledAt).toLocaleString()} · {i.durationMinutes} min</p></div><Status value={i.status}/></div>):<p className="text-muted">No upcoming interviews.</p>}<Link className={btn+' inline-block'} to="/dashboard/interviews">View interviews</Link></Panel><Panel title="Feedback awaiting submission">{pending.length?pending.slice(0,5).map(i=><div key={i.interviewId} className="border-b border-border pb-3"><p className="font-semibold">{i.jobTitle||`Application #${i.applicationId}`}</p><p className="text-sm text-muted">{new Date(i.scheduledAt).toLocaleString()}</p></div>):<p className="text-muted">You have no pending evaluations.</p>}<Link className={btn+' inline-block'} to="/dashboard/feedback">Manage feedback</Link></Panel></div></>
    }}</Result>
  </div>
}
