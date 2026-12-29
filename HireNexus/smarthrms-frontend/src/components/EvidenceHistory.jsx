import {useState} from 'react'
import {api} from '../api/axios'
import {get,post} from '../services/hrms'
import {Panel,Result,Action,Form} from './UI'
import {useLoad} from './useLoad'
function parse(s){try{const x=JSON.parse(s);return Array.isArray(x)?{evidence:x,missing:[]}:x}catch{return {evidence:[],missing:[]}}}
async function pdf(applicationId,id){const {data}=await api.get(`/recruitment/evidence/${applicationId}/snapshot/${id}/pdf`,{responseType:"blob"});const url=URL.createObjectURL(data),a=document.createElement("a");a.href=url;a.download="resume-snapshot-"+id+".pdf";a.click();setTimeout(()=>URL.revokeObjectURL(url),1000)}
export function EvidenceHistory({applicationId}){
 const state=useLoad(()=>get('/recruitment/evidence/'+applicationId),[applicationId])
 const notes=useLoad(()=>get('/recruitment/evidence/'+applicationId+'/notes'),[applicationId])
 const [confirmed,setConfirmed]=useState(false)
 return <Panel title="Evidence-based resume review">
 <p className="text-sm text-muted">Gemini proposes excerpts, and HireNexus checks each against the supplied PDF page and job text. A verified quotation is not proof of a candidate's suitability. Use human review.</p>
 <label className="flex items-center gap-2 text-sm"><input type="checkbox" checked={confirmed} onChange={e=>setConfirmed(e.target.checked)}/> I confirm this is synthetic test data and approve storing the reviewed PDF and excerpts for 30 days.</label>
 {confirmed&&<Action run={()=>post('/recruitment/evidence/'+applicationId,{syntheticConfirmed:true})} after={state.reload}>Generate evidence snapshot</Action>}
 <Result state={state}>{rows=>rows.length?rows.map((r,i)=><details key={r.id} open={i===0} className="border border-border rounded-lg p-3"><summary className="cursor-pointer font-medium">Snapshot #{r.id} · {new Date(r.created_at).toLocaleString()}</summary>
 <p className="text-xs break-all text-muted mt-2">Resume SHA-256: {r.resume_hash}</p><p className="text-xs break-all text-muted">Job SHA-256: {r.job_hash}</p>
 {parse(r.analysis).evidence.length?parse(r.analysis).evidence.map((e,i)=><div key={i} className="mt-3 rounded bg-ivory p-3"><strong>{e.requirement}</strong><blockquote className="text-sm mt-2">“{e.quote}”</blockquote><p className="text-xs text-muted">Resume page {e.page}</p></div>):<p className="text-sm mt-2">No exact evidence verified. Review manually; absence of evidence does not indicate absence of skills.</p>}{parse(r.analysis).missing?.length>0&&<div className="mt-3"><strong>Evidence not located by AI (verify manually)</strong><ul className="list-disc pl-5">{parse(r.analysis).missing.map(m=><li key={m}>{m}</li>)}</ul></div>}
 <div className="mt-3"><Action run={()=>pdf(applicationId,r.id)}>Download reviewed PDF</Action></div></details>):<p className="text-muted text-sm">No saved snapshots.</p>}</Result>
 <h3 className="font-semibold">Human review rubric · v1</h3>
 <p className="text-sm text-muted">Manual fallback: record observed evidence even when Gemini or PDF storage is unavailable. Avoid personal or demographic information.</p>
 <Form fields={[{name:'criterion',options:['TECHNICAL','PROJECT_EVIDENCE','COMMUNICATION','ROLE_REQUIREMENTS']},{name:'assessment',options:['EVIDENCED','NEEDS_REVIEW','NOT_OBSERVED']},{name:'notes',label:'Reviewer notes'}]} submit={b=>post('/recruitment/evidence/'+applicationId+'/notes',b)} after={notes.reload} label="Add review note"/>
 <Result state={notes}>{rows=>rows.map(r=><div key={r.id} className="border-t border-border pt-3"><strong>{r.criterion.replaceAll('_',' ')} · {r.assessment.replaceAll('_',' ')}</strong><p className="text-sm whitespace-pre-wrap">{r.notes}</p><small className="text-muted">{r.reviewer} · {new Date(r.created_at).toLocaleString()}</small></div>)}</Result></Panel>
}
