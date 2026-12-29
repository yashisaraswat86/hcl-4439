import {Availability,Booking,Analytics,NotificationMonitoring} from '../components/ReleaseFeatures'
import InterviewerFeedback from './InterviewerFeedback'
import InterviewerDashboard from './InterviewerDashboard'
import CandidateProfile from './CandidateProfile'
import Admin from './Admin'
import Offers, {OfferDetails} from './Offers'
import Interviews from './Interviews'
import CandidateDetails, {CandidateList} from './CandidateDetails'
import Jobs from './Jobs'
import Pipeline from './Pipeline'
import {lazy,Suspense} from 'react'
const Overview=lazy(()=>import('./Overview'))
import {useState} from 'react'
import {Navigate,useParams,useSearchParams} from 'react-router-dom'
import {useAuth} from '../context/auth'
import {menus} from '../layouts/menus'
import {get,patch,statuses} from '../services/hrms'
import {Panel,Result,Form,field} from '../components/UI'
import {useLoad} from '../components/useLoad'
const select=(name,options)=>({name,options})
function Applications({user,mode}){const staff=user.role!=='CANDIDATE';const jobs=useLoad(()=>staff?get('/jobs'):Promise.resolve([]),[staff]);const [job,setJob]=useState(new URLSearchParams(location.search).get('job')||''),[selection,setChosen]=useState(()=>Number(new URLSearchParams(location.search).get('application'))||null);const path=staff?`/applications/job/${job}`:'/applications';const state=useLoad(()=>staff&&!job?Promise.resolve([]):get(path),[path,staff,job]);const chosen=selection??(!staff?state.data?.[0]?.applicationId:null);return <div className="space-y-5">{staff&&<Panel title="Select job"><Result state={jobs}>{items=><select className={field} value={job} onChange={e=>{setJob(e.target.value);setChosen(null)}}><option value="">Choose a job</option>{items.map(j=><option key={j.id} value={j.id}>{j.title}</option>)}</select>}</Result></Panel>}<div className="grid lg:grid-cols-[1fr_2fr] gap-4"><CandidateList state={state} chosen={chosen} onChoose={setChosen} staff={staff}/><div className="space-y-4">{chosen&&state.data?.some(a=>a.applicationId===chosen)?(()=>{const a=state.data.find(x=>x.applicationId===chosen);return <CandidateDetails key={chosen} application={a} user={user} mode={mode} profile={<>{staff&&<><Form fields={[select('status',statuses)]} submit={b=>patch(`/applications/${chosen}/status`,b)} after={state.reload}/></>}</>} interviews={<Interviews user={user} applicationId={chosen}/>} offer={<OfferDetails key={`offer-${chosen}`} application={a} user={user} onChange={state.reload}/>}/>})():<Panel title="Application details"><p>Select an application to view its details.</p></Panel>}</div></div></div>}
function CandidateApplications({user}){
  const [params,setParams]=useSearchParams()
  const view=params.get('view') || 'progress'
  return <div className="space-y-5"><nav aria-label="Application views" className="flex flex-wrap gap-2">
    {[['progress','Applications'],['booking','Interview booking'],['offers','Offers']].map(([value,label])=><button key={value} aria-pressed={view===value} onClick={()=>setParams(value==='progress'?{}:{view:value})} className={`rounded-lg border px-4 py-2 text-sm ${view===value?'bg-midnight text-white':'bg-white text-midnight'}`}>{label}</button>)}
  </nav>{view==='booking'?<Booking/>:view==='offers'?<Offers user={user}/>:<Applications user={user} mode="applications"/>}</div>
}
export default function Workspace(){const {user}=useAuth(),{page='dashboard'}=useParams();if(user.role==='CANDIDATE'&&['booking','offers'].includes(page))return <Navigate to={'/dashboard/applications?view='+page} replace/>;if(page==='interviews'&&user.role==='CANDIDATE')return <Navigate to="/dashboard/applications" replace/>;if(page==='overview')return <Navigate to="/dashboard" replace/>;const allowed=menus[user.role]?.map(x=>x.toLowerCase());if(!allowed?.includes(page)&&!(user.role==='ADMIN'&&page==='candidates'))return <p>Page unavailable for your role.</p>;return <div className="space-y-5">{page!=='dashboard'&&<h1 className="text-3xl font-bold text-midnight capitalize">{page}</h1>}{page==='dashboard'?(user.role==='INTERVIEWER'?<InterviewerDashboard user={user}/>:<Suspense fallback={<p>Loading dashboard…</p>}><Overview user={user}/></Suspense>):page==='applications'&&user.role==='CANDIDATE'?<CandidateApplications user={user}/>:page==='booking'?<Booking/>:page==='availability'?<Availability user={user}/>:page==='analytics'?<Analytics/>:page==='notifications'?<NotificationMonitoring/>:page==='jobs'?<Jobs user={user}/>:page==='pipeline'?<Pipeline/>:page==='offers'?<Offers user={user}/>:page==='profile'?<CandidateProfile user={user}/>:page==='feedback'&&user.role==='INTERVIEWER'?<InterviewerFeedback user={user}/>:page==='interviews'?<Interviews key={page} user={user}/>:['users','employees','departments'].includes(page)?<Admin page={page}/>:<Applications key={page} user={user} mode={page}/>}</div>}
