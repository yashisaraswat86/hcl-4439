import { useState } from 'react'
import { CalendarDays, RefreshCw } from 'lucide-react'
import { get } from '../services/hrms'
import { Panel, Result, field, btn } from './UI'
import { useLoad } from './useLoad'

const today = () => {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

const displayTime = (value, date) => {
  // Backend stores local date-times; do not convert them to UTC.
  const [day, time] = value.split('T')
  if (day !== date && time?.startsWith('00:00')) return 'Midnight (next day)'
  return time?.slice(0, 5) || value
}

export default function InterviewerAvailability({ people, refreshKey }) {
  const [interviewer, setInterviewer] = useState('')
  const [date, setDate] = useState(today)
  const ready = Boolean(interviewer && date)
  const state = useLoad(
    () => ready
      ? get(`/interviews/availability?interviewerId=${encodeURIComponent(interviewer)}&date=${encodeURIComponent(date)}`)
      : Promise.resolve([]),
    [interviewer, date, refreshKey]
  )

  return (
    <Panel title="Interviewer availability">
      <div className="grid sm:grid-cols-2 gap-3">
        <label className="text-sm space-y-1">
          <span className="block">Interviewer</span>
          <select className={field} value={interviewer} onChange={e => setInterviewer(e.target.value)}>
            <option value="">Choose an interviewer</option>
            {people.map(p => <option key={p.id} value={p.id}>{p.name}</option>)}
          </select>
        </label>
        <label className="text-sm space-y-1">
          <span className="block">Date</span>
          <input className={field} type="date" value={date} onChange={e => setDate(e.target.value)} />
        </label>
      </div>
      {ready ? (
        <>
          <div className="flex flex-wrap justify-between items-center gap-2">
            <p className="text-sm text-muted inline-flex gap-2 items-center"><CalendarDays size={16} /> Busy periods · scheduling time</p>
            <button type="button" className={btn} disabled={state.loading} onClick={state.reload}>
              <span className="inline-flex gap-2 items-center"><RefreshCw size={14} /> Refresh</span>
            </button>
          </div>
          <Result state={state}>{slots => slots.length ? (
            <div className="space-y-2">
              {slots.map(({start, end}) => (
                <div className="rounded-lg bg-red-50 border border-red-200 flex flex-wrap items-center justify-between gap-2 p-3 text-sm" key={start}>
                  <span className="font-medium text-midnight">{displayTime(start, date)} – {displayTime(end, date)}</span>
                  <span className="text-red-800">Booked</span>
                </div>
              ))}
              <p className="text-sm text-muted">Booking is checked again on submission, including the candidate's other interviews.</p>
            </div>
          ) : (
            <div className="rounded-lg bg-green-50 border border-green-200 p-3 text-sm text-green-800">No active interviews booked on this date. Working hours and external calendar events are not tracked.</div>
          )}</Result>
        </>
      ) : <p className="text-sm text-muted">Select an interviewer and date to view their booked time slots across all jobs.</p>}
    </Panel>
  )
}
