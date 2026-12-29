import {Link} from 'react-router-dom'
import {BriefcaseBusiness, FileText, CalendarDays, CheckCircle2, ArrowRight, RefreshCw} from 'lucide-react'
import {get, statuses} from '../services/hrms'
import {Result, Panel} from '../components/UI'
import {useLoad} from '../components/useLoad'

export default function CandidateDashboard({user}) {
  const state = useLoad(async () => {
    const [jobs, applications] = await Promise.all([get('/jobs/published'), get('/applications')])
    const results=await Promise.allSettled(applications.map(async a=>(await get(`/interviews/application/${a.applicationId}`)).map(i=>({...i,jobTitle:a.jobTitle,applicationId:a.applicationId}))))
    return {jobs, applications, interviews:results.flatMap(r=>r.status==='fulfilled'?r.value:[]), incomplete:results.some(r=>r.status==='rejected')}
  }, [user.id])
  return <div className="space-y-6">
    <section className="rounded-2xl bg-midnight text-white p-7 md:p-10 flex flex-wrap justify-between items-center gap-6">
      <div className="max-w-xl"><p className="text-xs tracking-widest uppercase text-soft-gold">Your career workspace</p><h1 className="text-3xl md:text-4xl font-bold mt-3">Welcome, {user.name}</h1><p className="mt-3 text-soft-gold">Discover opportunities and follow every step of your hiring journey.</p><Link to="/dashboard/jobs" className="inline-flex items-center gap-2 mt-6 bg-soft-gold text-midnight font-semibold rounded-lg px-5 py-3">Explore jobs <ArrowRight size={17}/></Link></div>
      <button onClick={state.reload} className="inline-flex items-center gap-2 rounded-lg border border-soft-gold px-4 py-2 text-sm"><RefreshCw size={16}/> Refresh</button>
    </section>
    <Result state={state}>{({jobs,applications,interviews,incomplete})=>{
      const count = status => applications.filter(a=>a.status===status).length
      const cards = [{label:'Open opportunities',value:jobs.length,Icon:BriefcaseBusiness,to:'jobs'},{label:'My applications',value:applications.length,Icon:FileText,to:'applications'},{label:'Interview stage',value:count('INTERVIEW'),Icon:CalendarDays,to:'applications'},{label:'Selected or hired',value:count('SELECTED')+count('HIRED'),Icon:CheckCircle2,to:'applications'}]
      const upcoming=interviews.filter(i=>['SCHEDULED','RESCHEDULED'].includes(i.status)&&new Date(i.scheduledAt)>=new Date()).sort((a,b)=>new Date(a.scheduledAt)-new Date(b.scheduledAt))
      return <><Panel title="Upcoming interviews">{incomplete&&<p className="text-sm text-muted">Some interview schedules could not be loaded.</p>}{upcoming.length?upcoming.slice(0,3).map(i=><Link key={i.interviewId} to={`/dashboard/applications?application=${i.applicationId}`} className="flex items-center justify-between gap-3 border border-border rounded-xl p-4"><div><p className="font-semibold">{i.jobTitle}</p><p className="text-sm text-muted">{new Date(i.scheduledAt).toLocaleString()} · {i.durationMinutes} minutes</p></div><ArrowRight size={18}/></Link>):<p className="text-sm text-muted">No upcoming interviews found.</p>}</Panel><div className="grid sm:grid-cols-2 xl:grid-cols-4 gap-4">{cards.map(({label,value,Icon,to})=><Link key={label} to={`/dashboard/${to}`} className="hr-panel bg-white border border-border rounded-2xl p-5 hover:border-champagne"><div className="flex justify-between items-center"><span className="bg-soft-gold text-midnight rounded-xl p-3"><Icon size={22}/></span><ArrowRight size={16} className="text-muted"/></div><p className="mt-4 text-sm text-muted">{label}</p><p className="mt-2 text-3xl font-bold text-midnight">{value}</p></Link>)}</div>
      <div className="grid lg:grid-cols-[1.4fr_1fr] gap-5"><Panel title="Your application progress"><p className="text-sm text-muted">Current application stages</p>{applications.length? <div className="space-y-4">{statuses.map(s=><div key={s}><div className="flex justify-between text-sm mb-1"><span className="capitalize">{s.toLowerCase()}</span><span>{count(s)}</span></div><div className="h-2 rounded-full bg-ivory overflow-hidden"><div className="h-full rounded-full bg-champagne" style={{width:`${count(s)/applications.length*100}%`}}/></div></div>)}</div>:<div className="rounded-xl bg-ivory p-6 text-sm text-muted">No applications yet. Explore open jobs to begin.</div>}<Link to="/dashboard/applications" className="inline-flex gap-2 items-center text-champagne-dark font-semibold text-sm">View applications <ArrowRight size={16}/></Link></Panel>
      <Panel title="Your next steps"><div className="space-y-3">{[{title:'Manage your resume',detail:'Keep your PDF resume ready for recruiters.',to:'profile',Icon:FileText},{title:'Prepare for interviews',detail:'Review your interview schedule.',to:'applications',Icon:CalendarDays},{title:'Review your offers',detail:'View offers and respond when ready.',to:'applications?view=offers',Icon:CheckCircle2}].map(({title,detail,to,Icon})=><Link key={title} to={`/dashboard/${to}`} className="flex gap-3 items-center border border-border rounded-xl p-4 hover:bg-ivory"><Icon size={22} className="shrink-0 text-champagne-dark"/><div className="flex-1"><p className="font-semibold text-midnight">{title}</p><p className="text-xs text-muted mt-1">{detail}</p></div><ArrowRight size={16} className="shrink-0 text-muted"/></Link>)}</div></Panel></div></>
    }}</Result>
  </div>
}
