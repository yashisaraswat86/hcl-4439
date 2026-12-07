import {useState} from 'react'
import {CalendarCheck, ClipboardList, CheckCircle, ClipboardCheck, RefreshCw} from 'lucide-react'
import {get} from '../services/hrms'
import {useLoad} from '../components/useLoad'
import {Panel, Result, btn} from '../components/UI'
import {Feedback} from './Interviews'

export default function InterviewerFeedback({user}) {
  const [tab,setTab]=useState('pending')
  const [selected,setSelected]=useState(null)
  const state=useLoad(async()=>{
    const interviews=await get('/interviews/me')
    return Promise.all(interviews.filter(i=>i.status==='COMPLETED').map(async item=>({item,rows:await get(`/interview-feedback/interview/${item.interviewId}`)})))
  },[user.id])
  return <div className="space-y-5">
    <div className="flex flex-wrap items-center justify-between gap-3"><p className="text-muted">Evaluate candidates and review your submitted assessments.</p><button className={btn} onClick={state.reload}><RefreshCw size={16} className="inline mr-2"/>Refresh</button></div>
    <Result state={state}>{records=>{
      const pending=records.filter(r=>!r.rows.length)
      const submitted=records.filter(r=>r.rows.length)
      const visible=tab==='pending'?pending:submitted
      return <><div className="grid sm:grid-cols-3 gap-4">{[['Completed interviews',records.length,CalendarCheck],['Pending feedback',pending.length,ClipboardList],['Submitted feedback',submitted.length,CheckCircle]].map(([label,count,Icon])=><article key={label} className="bg-white border border-border rounded-xl p-5"><Icon className="text-champagne" size={24}/><p className="text-sm text-muted mt-3">{label}</p><p className="text-3xl font-bold text-midnight mt-2">{count}</p></article>)}</div>
      <Panel title="Candidate evaluations"><div className="flex flex-wrap gap-2 border-b border-border pb-3">{[['pending',`Pending feedback (${pending.length})`],['submitted',`Submitted (${submitted.length})`]].map(([value,label])=><button key={value} aria-pressed={tab===value} onClick={()=>{setTab(value);setSelected(null)}} className={`rounded-lg px-4 py-2 text-sm font-medium ${tab===value?'bg-midnight text-white':'bg-ivory text-midnight'}`}>{label}</button>)}</div>
      {visible.length?visible.map(({item})=><article key={item.interviewId} className="border border-border rounded-xl p-4 space-y-4"><div className="flex flex-wrap items-center justify-between gap-3"><div><p className="font-semibold text-midnight">{item.candidateName||item.jobTitle||`Application #${item.applicationId}`}</p><p className="text-sm text-muted">{new Date(item.scheduledAt).toLocaleString()} · {item.durationMinutes} min</p></div><button className={btn} onClick={()=>setSelected(selected===item.interviewId?null:item.interviewId)}>{selected===item.interviewId?'Close':tab==='pending'?'Submit feedback':'View feedback'}</button></div>{selected===item.interviewId&&<Feedback item={item} interviewer staff={false} onSubmitted={()=>{setSelected(null);state.reload()}}/>}</article>):<div className="py-12 text-center"><ClipboardCheck className="mx-auto text-champagne mb-3" size={36}/><p className="font-semibold text-midnight">{tab==='pending'?'No pending evaluations':'No submitted feedback yet'}</p><p className="text-sm text-muted mt-2">{tab==='pending'?'Completed interviews awaiting feedback will appear here.':'Your submitted assessments will appear here.'}</p></div>}</Panel></>
    }}</Result>
  </div>
}
