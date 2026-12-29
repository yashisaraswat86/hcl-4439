import {Link} from 'react-router-dom'
import {Users, Building2, BriefcaseBusiness, Contact, RefreshCw} from 'lucide-react'
import {PieChart, Pie, Cell, ResponsiveContainer, Tooltip} from 'recharts'
import {get} from '../services/hrms'
import {Panel, Result, btn} from '../components/UI'
import {useLoad} from '../components/useLoad'

const colors = ['#172B42','#B08A50','#94A3B8','#CBD5E1']
async function loadDashboard(){
  const [users, employees, departments, jobs] = await Promise.all(['/admin/users','/employees','/departments','/jobs'].map(get))
  return {users, employees, departments, jobs}
}
export default function AdminDashboard(){
  const state = useLoad(loadDashboard, [])
  return <div className="space-y-6">
    <header className="flex flex-wrap items-center justify-between gap-4"><div><p className="text-xs font-semibold uppercase tracking-widest text-champagne-dark">Administration</p><h1 className="mt-2 text-3xl font-bold text-midnight">Workforce overview</h1><p className="mt-2 text-sm text-muted">Monitor your workforce and recruitment operations.</p></div><button className={btn} onClick={state.reload}><RefreshCw size={16} className="inline mr-2"/>Refresh</button></header>
    <Result state={state}>{({users,employees,departments,jobs})=>{
      const cards = [['Total employees',employees.length,Users],['Departments',departments.length,Building2],['Published jobs',jobs.filter(j=>j.status==='PUBLISHED').length,BriefcaseBusiness],['Total users',users.length,Contact]]
      const distribution = departments.map(d=>({name:d.name,count:employees.filter(e=>e.departmentCode===d.code).length})).sort((a,b)=>b.count-a.count)
      const unassigned=employees.filter(e=>!departments.some(d=>d.code===e.departmentCode)).length
      if(unassigned) distribution.push({name:'Unassigned / unknown',count:unassigned})
      const statuses=['ACTIVE','ONBOARDING','INACTIVE','TERMINATED'].map((name,i)=>({name,value:employees.filter(e=>e.status===name).length,color:colors[i]}))
      const jobStatuses=[...new Set(['PUBLISHED','DRAFT',...jobs.map(j=>j.status)])].map(name=>({name,count:jobs.filter(j=>j.status===name).length}))
      return <>
        <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">{cards.map(([label,count,Icon])=><Link to={`/dashboard/${({'Total employees':'employees',Departments:'departments','Published jobs':'jobs','Total users':'users'})[label]}`} key={label} className="hr-panel rounded-xl border border-border bg-white p-4 hover:border-champagne"><div className="flex justify-between items-start gap-2"><span className="text-sm font-medium text-muted">{label}</span><span className="rounded-xl bg-soft-gold p-3 text-midnight"><Icon size={20}/></span></div><p className="mt-3 text-4xl font-bold text-midnight tabular-nums">{count}</p></Link>)}</div>
        <div className="grid lg:grid-cols-2 gap-5">
          <Panel title="Department distribution"><p className="text-sm text-muted">Employee records across departments</p><div className="space-y-4 max-h-80 overflow-auto pr-2">{distribution.length?distribution.map(d=><div key={d.name}><div className="flex justify-between gap-3 text-sm mb-2"><span>{d.name}</span><strong>{d.count}</strong></div><div className="h-2.5 rounded-full bg-ivory"><div className="h-full rounded-full bg-midnight-light" style={{width:`${employees.length?d.count/employees.length*100:0}%`}}/></div></div>):<p className="text-muted py-8">No departments yet.</p>}</div></Panel>
          <Panel title="Employee status"><p className="text-sm text-muted">Current workforce composition</p>{employees.length?<div className="relative h-44 min-w-0"><ResponsiveContainer width="100%" height="100%"><PieChart><Pie data={statuses.filter(s=>s.value)} dataKey="value" nameKey="name" innerRadius="62%" outerRadius="88%" stroke="none">{statuses.filter(s=>s.value).map(s=><Cell key={s.name} fill={s.color}/>)}</Pie><Tooltip/></PieChart></ResponsiveContainer><div className="pointer-events-none absolute inset-0 flex flex-col items-center justify-center"><strong className="text-3xl text-midnight">{employees.length}</strong><span className="text-xs text-muted">Employees</span></div></div>:<p className="py-16 text-center text-muted">No employee records yet.</p>}<div className="grid grid-cols-2 gap-3">{statuses.map(s=><div key={s.name} className="flex items-center gap-2 text-xs"><span className="size-2.5 rounded-full" style={{background:s.color}}/><span className="capitalize">{s.name.toLowerCase()}</span><strong className="ml-auto">{s.value} ({employees.length?Math.round(s.value/employees.length*100):0}%)</strong></div>)}</div></Panel>
        </div>
        <div className="grid lg:grid-cols-2 gap-5"><Panel title="User distribution">{['ADMIN','RECRUITER','INTERVIEWER','CANDIDATE'].map(role=>{const count=users.filter(u=>u.role===role).length;return <div key={role}><div className="flex justify-between text-sm mb-1"><span className="capitalize">{role.toLowerCase()}</span><strong>{count}</strong></div><div className="h-2 rounded-full bg-ivory"><div className="h-full rounded-full bg-champagne" style={{width:`${users.length?count/users.length*100:0}%`}}/></div></div>})}</Panel><Panel title="Recruitment overview"><p className="text-sm text-muted">Current job posting status</p><div className="grid grid-cols-2 gap-3">{jobStatuses.map(s=><div key={s.name} className="rounded-xl bg-ivory p-4"><p className="text-sm text-muted capitalize">{s.name.toLowerCase()} jobs</p><p className="text-3xl font-bold text-midnight mt-2">{s.count}</p></div>)}</div>{jobs.length>0&&<div className="flex h-3 overflow-hidden rounded-full" aria-label="Job status proportions">{jobStatuses.map((s,i)=><div key={s.name} title={`${s.name}: ${s.count}`} style={{width:`${s.count/jobs.length*100}%`,background:colors[i%colors.length]}}/>)}</div>}</Panel></div>
      </>
    }}</Result>
  </div>
}
