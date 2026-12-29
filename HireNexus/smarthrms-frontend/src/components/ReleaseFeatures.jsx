import {useState,useRef} from 'react'
import {api} from '../api/axios'
import {get,post} from '../services/hrms'
import {Panel,Result,Status,Action,Form,field,btn} from './UI'
import {useLoad} from './useLoad'

const fmt=v=>v?new Date(v).toLocaleString():'—'
const dateKey=d=>`${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`
const defaults={days:'1,2,3,4,5',startTime:'09:00',endTime:'18:00',breakStart:'',breakEnd:'',bufferMinutes:0,skills:''}
export function Availability({user}){
 const state=useLoad(()=>get('/recruitment/preferences'),[])
 return <Result state={state}>{data=><AvailabilityEditor key={JSON.stringify(data)} data={data} user={user} reload={state.reload}/>}</Result>
}
function AvailabilityEditor({data,user,reload}){
 const [p,setP]=useState(data.preferences||defaults)
 const change=(k,v)=>setP(o=>({...o,[k]:v}))
 return <div className="space-y-5"><Panel title="Working preferences">
 <p className="text-sm text-muted">Times use the workspace timezone. Saved preferences constrain new bookings. Reschedule existing interviews before saving conflicting working hours or leave.</p>
 <div className="flex flex-wrap gap-3">{['Mon','Tue','Wed','Thu','Fri','Sat','Sun'].map((d,i)=><label key={d} className="flex items-center gap-1"><input type="checkbox" checked={p.days.split(',').includes(String(i+1))} onChange={e=>change('days',Array.from(new Set(e.target.checked?[...p.days.split(',').filter(Boolean),String(i+1)]:p.days.split(',').filter(x=>x!==String(i+1)))).sort().join(','))}/>{d}</label>)}</div>
 <div className="grid sm:grid-cols-2 gap-3">{[['startTime','Working from'],['endTime','Working until'],['breakStart','Break start (optional)'],['breakEnd','Break end (optional)']].map(([k,l])=><label key={k}>{l}<input className={field} type="time" value={p[k]||''} onChange={e=>change(k,e.target.value)}/></label>)}
 <label>Buffer between interviews (minutes)<input type="number" min="0" max="120" className={field} value={p.bufferMinutes} onChange={e=>change('bufferMinutes',Number(e.target.value))}/></label>
 {user.role==='INTERVIEWER'&&<label>Interview skills (comma-separated)<input className={field} maxLength={500} value={p.skills} onChange={e=>change('skills',e.target.value)} placeholder="Java, SQL, Spring Boot"/></label>}</div>
 <Action run={()=>api.put('/recruitment/preferences',p)} after={reload}>Save availability</Action>
 </Panel><Panel title="Unavailable periods">
 <Form fields={[{name:'start',type:'datetime-local',label:'From'},{name:'end',type:'datetime-local',label:'Until'}]} submit={b=>post('/recruitment/leave',b)} after={reload} label="Add unavailable period"/>
 {data.leave.map(l=><div className="flex flex-wrap items-center justify-between border-t border-border pt-3" key={l.id}><span>{fmt(l.start)} — {fmt(l.end)}</span><Action run={()=>api.delete('/recruitment/leave/'+l.id)} after={reload}>Remove</Action></div>)}
 {!data.leave.length&&<p className="text-muted text-sm">No unavailable periods.</p>}</Panel></div>
}
export function SmartScheduling({applicationId,people}){
 const [date,setDate]=useState(()=>dateKey(new Date(Date.now()+86400000))),[duration,setDuration]=useState(30),[person,setPerson]=useState(''),[skill,setSkill]=useState(''),[link,setLink]=useState(''),[slots,setSlots]=useState([]),[selected,setSelected]=useState([]),[searched,setSearched]=useState(false)
 const requestVersion=useRef(0)
 const reset=()=>{requestVersion.current++;setSlots([]);setSelected([]);setSearched(false)}
 const find=async()=>{reset();const version=requestVersion.current;const q=new URLSearchParams({date,durationMinutes:String(duration)});if(person)q.set('interviewerId',person);if(skill.trim())q.set('skill',skill.trim());const result=await get('/recruitment/slots/'+applicationId+'?'+q);if(version===requestVersion.current){setSlots(result);setSearched(true)}}
 return <div className="bg-ivory rounded-xl border border-border p-4 space-y-3"><h3 className="font-semibold">Smart slot suggestions</h3><p className="text-sm text-muted">Find overlapping availability and send up to three options. A slot is confirmed only when the candidate claims it.</p>
 <div className="grid sm:grid-cols-2 gap-3"><label>Date<input className={field} type="date" min={dateKey(new Date())} value={date} onChange={e=>{setDate(e.target.value);reset()}}/></label>
 <label>Duration (minutes)<input className={field} type="number" min="15" max="240" value={duration} onChange={e=>{setDuration(Number(e.target.value));reset()}}/></label>
 <label>Interviewer<select className={field} value={person} onChange={e=>{setPerson(e.target.value);reset()}}><option value="">Any interviewer</option>{people.map(p=><option key={p.id} value={p.id}>{p.name}</option>)}</select></label>
 <label>Skill (optional)<input className={field} value={skill} onChange={e=>{setSkill(e.target.value);reset()}} placeholder="Java"/></label></div>
 <Action run={find}>Find free slots</Action>
 {searched&&(!slots.length?<p>No matching slots. Try another date or interviewer.</p>:<><div className="max-h-72 overflow-auto space-y-2">{slots.map(s=>{const key=s.interviewerId+'|'+s.start;return <label key={key} className="flex gap-2 items-center border border-border rounded bg-white p-3"><input type="checkbox" checked={selected.includes(key)} disabled={!selected.includes(key)&&selected.length>=3} onChange={e=>setSelected(old=>e.target.checked?[...old,key]:old.filter(x=>x!==key))}/><span>{fmt(s.start)} · {s.interviewerName} <small className="text-muted">({s.bookedMinutes} min booked)</small></span></label>})}</div>
 <label>Meeting link (optional)<input className={field} type="url" value={link} onChange={e=>setLink(e.target.value)} placeholder="https://…"/></label>
 {selected.length>0&&<Action run={()=>post('/recruitment/invites/'+applicationId,{durationMinutes:duration,meetingLink:link,choices:slots.filter(s=>selected.includes(s.interviewerId+'|'+s.start)).map(s=>({interviewerId:s.interviewerId,start:s.start}))})} after={reset}>Send booking invitation ({selected.length})</Action>}</>)}</div>
}
export function Booking(){
 const state=useLoad(()=>get('/recruitment/invites/me'),[])
 return <Panel title="Interview booking invitations"><Result state={state}>{rows=>rows.length?rows.map(r=><article key={r.id} className="border border-border rounded-xl p-4 space-y-3"><div className="flex justify-between"><strong>{r.title}</strong><Status value={r.state}/></div><p className="text-sm">Respond by {fmt(r.expires_at)} · {r.duration_minutes} minutes</p>{r.slots.map(s=><div key={s.id} className="flex flex-wrap justify-between gap-2 border-t border-border pt-3"><span>{fmt(s.starts_at)} · {s.interviewer_name}</span>{r.state==='OPEN'&&new Date(s.starts_at)>new Date()&&<Action run={()=>post('/recruitment/invites/'+r.id+'/claim',{slotId:s.id})} after={state.reload}>Confirm slot</Action>}</div>)}{r.state==='CLAIMED'&&<p>Confirmed. See your application interviews for details.</p>}</article>):<p className="text-muted">No booking invitations yet.</p>}</Result></Panel>
}
export function ApplicationHistory({applicationId,staff,refreshKey}){
 const timeline=useLoad(()=>get('/recruitment/timeline/'+applicationId),[applicationId,refreshKey])
 const requests=useLoad(()=>get('/recruitment/reschedule/application/'+applicationId),[applicationId,refreshKey])
 return <><Panel title="Rescheduling requests"><Result state={requests}>{rows=>rows.length?rows.map(r=><div key={r.id} className="border-b border-border pb-3 space-y-2"><div className="flex justify-between"><strong>Interview #{r.interview_id}</strong><Status value={r.state}/></div><p className="text-sm whitespace-pre-wrap">{r.reason}</p><small>{fmt(r.created_at)}</small>{staff&&r.state==='PENDING'&&<div className="space-y-2"><p className="text-sm">Reschedule the interview above to approve this request, or decline it.</p><Action run={()=>post('/recruitment/reschedule/'+applicationId+'/'+r.id+'/decline')} after={()=>{requests.reload();timeline.reload()}}>Decline request</Action></div>}</div>):<p className="text-muted">No requests yet.</p>}</Result></Panel>
 <Panel title="Application activity"><Result state={timeline}>{data=>data.events.length?<ol className="space-y-3">{data.events.map((r,i)=><li key={i} className="border-l-2 border-champagne pl-3"><strong>{r.action_name.replaceAll('_',' ')}</strong><p className="text-sm">{r.entity_type}{r.from_state?' · '+r.from_state+' → ':r.to_state?' · ':''}{r.to_state||''}</p><small className="text-muted">{fmt(r.created_at)}{r.actor?' · '+r.actor:''}</small></li>)}</ol>:<p className="text-muted">History starts after the upgrade.</p>}</Result></Panel></>
}
function Metric({label,value}){return <div className="bg-white border border-border rounded-xl p-4"><p className="text-sm text-muted">{label}</p><p className="text-2xl font-bold text-midnight">{value??'—'}</p></div>}
function Table({rows,cols}){return rows?.length?<div className="overflow-x-auto"><table className="w-full text-sm text-left"><thead className="bg-ivory"><tr>{cols.map(([key,label])=><th className="p-2" key={key}>{label}</th>)}</tr></thead><tbody>{rows.map((r,i)=><tr className="border-b border-border" key={i}>{cols.map(([k,,render])=><td className="p-2" key={k}>{render?render(r[k],r):r[k]??'—'}</td>)}</tr>)}</tbody></table></div>:<p className="text-muted text-sm">No records.</p>}
function exportAnalytics(data){
 const rows=[['Section','Name','Value']]
 for(const r of data.statusCounts)rows.push(['Current application stages',r.status,r.count])
 for(const r of data.historicalStages)rows.push(['Historical stage reach',r.stage,r.count])
 for(const r of data.offerCounts)rows.push(['Offer status',r.status,r.count])
 for(const r of data.stageDwell)rows.push(['Average stage hours',r.stage,r.avg_hours])
 for(const r of data.workload){rows.push(['Interviewer workload minutes',r.interviewer,r.minutes]);rows.push(['Interviewer workload count',r.interviewer,r.interviews])}
 rows.push(['Time to hire','Average days',data.avgDaysToHire])
 const escape=v=>{let x=String(v??'');if(/^[=+@\-\t\r]/.test(x))x="'"+x;return '"'+x.replaceAll('"','""')+'"'}
 const url=URL.createObjectURL(new Blob([rows.map(r=>r.map(escape).join(',')).join('\r\n')],{type:'text/csv;charset=utf-8'}));const a=document.createElement('a');a.href=url;a.download='hirenexus-analytics.csv';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000)
}
export function Analytics(){
 const jobs=useLoad(()=>get('/jobs'),[]),[job,setJob]=useState('')
 const state=useLoad(()=>get('/recruitment/analytics'+(job?'?jobId='+job:'')),[job])
 return <div className="space-y-5"><Panel title="Recruitment analytics"><Result state={jobs}>{rows=><select className={field} value={job} onChange={e=>setJob(e.target.value)}><option value="">All authorized jobs</option>{rows.map(j=><option key={j.id} value={j.id}>{j.title}</option>)}</select>}</Result><Action run={()=>state.reload()}>Refresh</Action></Panel>
 <Result state={state}>{d=><><button className={btn} onClick={()=>exportAnalytics(d)}>Export analytics CSV</button><div className="grid sm:grid-cols-3 gap-3"><Metric label="Applications" value={d.statusCounts.reduce((n,r)=>n+Number(r.count),0)}/><Metric label="Currently hired" value={d.statusCounts.find(r=>r.status==='HIRED')?.count||0}/><Metric label="Average days to hire (recorded)" value={d.avgDaysToHire==null?'—':Number(d.avgDaysToHire).toFixed(1)}/></div>
 <div className="grid md:grid-cols-2 gap-4"><Panel title="Current application stages"><Table rows={d.statusCounts} cols={ [['status','Stage'],['count','Applications']]}/></Panel><Panel title="Offer outcomes"><Table rows={d.offerCounts} cols={ [['status','Status'],['count','Offers']]}/></Panel><Panel title="Historical stage reach"><p className="text-xs text-muted">Recorded activity since {d.historyFrom?fmt(d.historyFrom):'upgrade'}. Older transitions are not reconstructed.</p><Table rows={d.historicalStages} cols={ [['stage','Stage'],['count','Reached']]}/></Panel><Panel title="Average time in completed stages"><Table rows={d.stageDwell} cols={ [['stage','Stage'],['avg_hours','Hours',v=>v==null?'—':Number(v).toFixed(1)]]}/></Panel></div><Panel title="Upcoming interview workload"><Table rows={d.workload} cols={ [['interviewer','Interviewer'],['interviews','Interviews'],['minutes','Booked minutes']]}/></Panel></>}</Result></div>
}
export function NotificationMonitoring(){
 const state=useLoad(()=>get('/admin/notification-ops'),[])
 const [filter,setFilter]=useState('')
 const filtered=rows=>rows.filter(r=>(r.event_id+' '+r.event_type).toLowerCase().includes(filter.toLowerCase().trim()))
 return <div className="space-y-5"><Panel title="Notification operations"><Action run={()=>state.reload()}>Refresh</Action><input aria-label="Filter by event ID or type" placeholder="Filter by event ID or type" className={field} value={filter} onChange={e=>setFilter(e.target.value)}/><p className="text-sm text-muted">Broker acknowledgement and SMTP acceptance are distinct; SMTP acceptance does not prove inbox delivery.</p></Panel><Result state={state}>{d=><><div className="grid sm:grid-cols-3 gap-3"><Metric label="Broker acknowledged" value={d.published}/><Metric label="Pending publish" value={d.pending}/><Metric label="Retrying publish" value={d.retrying}/></div><Panel title="Notification service">{d.consumerAvailable?<><div className="grid sm:grid-cols-3 gap-3"><Metric label="SMTP accepted" value={d.consumer.smtpAccepted}/><Metric label="Skipped stale" value={d.consumer.skipped}/><Metric label="Failed" value={d.consumer.failed}/></div><Table rows={filtered(d.consumer.events)} cols={ [['event_id','Event ID'],['event_type','Type'],['state','State'],['failed_at','Last failure',fmt],['replayed_at','Replay',fmt],['action','Action',(_,r)=>r.state==='FAILED'&&d.consumer.replayEnabled?<Action run={()=>{if(!window.confirm('Replay this event? SMTP acceptance may be ambiguous.'))throw new Error('Replay cancelled');return post('/admin/notification-ops/replay/'+r.event_id)}} after={state.reload}>Replay</Action>:'—']]}/>{!d.consumer.replayEnabled&&<p className="text-xs text-muted">Replay is disabled in configuration.</p>}</>:<p className="text-amber-800">Consumer unavailable or internal token not configured.</p>}</Panel><Panel title="Latest outbox events"><Table rows={filtered(d.outbox)} cols={ [['event_id','Event ID'],['event_type','Type'],['attempts','Attempts'],['created_at','Created',fmt],['published_at','Published',fmt]]}/></Panel></>}</Result></div>
}
