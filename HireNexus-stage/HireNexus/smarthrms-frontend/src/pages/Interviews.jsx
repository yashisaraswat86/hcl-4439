import {SmartScheduling,ApplicationHistory} from '../components/ReleaseFeatures'
import {downloadCalendar} from '../utils/downloadCalendar'
import {Action} from '../components/UI'

import { useState } from 'react'
import {
  CalendarDays,
  ChevronLeft,
  ChevronRight,
  Clock,
  Video
} from 'lucide-react'

import { get, post, patch } from '../services/hrms'

import {
  Panel,
  Result,
  Form,
  Status,
  field,
  btn
} from '../components/UI'
import {useLoad} from '../components/useLoad'

import InterviewQuestions from '../components/InterviewQuestions'
import FeedbackSummary from '../components/FeedbackSummary'
import InterviewerAvailability from '../components/InterviewerAvailability'

const f = (name, type = 'text', extra = {}) => ({
  name,
  type,
  ...extra
})

const select = (name, options) => ({
  name,
  options
})

const dayKey = d =>
  `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`

const future = () => {

  const d = new Date(Date.now() + 60000)

  return `${dayKey(d)}T${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
}

export function Feedback({ item, interviewer, staff, onSubmitted }) {

  const state = useLoad(
    () => get(`/interview-feedback/interview/${item.interviewId}`),
    [item.interviewId]
  )

  return (
    <div className="space-y-3">

      <h3 className="font-semibold">
        Feedback scorecard
      </h3>

      <Result state={state}>
        {rows => (
          <>

            {rows.length ? (

              rows.map(r => (
                <div
                  key={r.id}
                  className="rounded-lg bg-ivory p-4 space-y-2"
                >

                  <div className="flex justify-between">
                    <strong>{r.interviewerName}</strong>
                    <Status value={r.recommendation} />
                  </div>

                  {[
                    ['Technical', r.technicalRating],
                    ['Communication', r.communicationRating]
                  ].map(([label, n]) => (

                    <div key={label}>

                      <div className="flex justify-between text-sm">
                        <span>{label}</span>
                        <span>{n}/5</span>
                      </div>

                      <div className="h-2 bg-gray-200 rounded-full">
                        <div
                          className="h-2 bg-champagne rounded-full"
                          style={{ width: `${n * 20}%` }}
                        />
                      </div>

                    </div>

                  ))}

                  <p>Strengths: {r.strengths}</p>

                  <p>
                    Improvement areas: {r.improvementAreas}
                  </p>

                  <p>Comments: {r.comments}</p>

                </div>
              ))

            ) : (

              <p className="text-muted">
                No feedback submitted.
              </p>

            )}

            {staff && item.status === 'COMPLETED' && rows.length > 0 && (
              <FeedbackSummary
                key={item.interviewId}
                interviewId={item.interviewId}
              />
            )}

            {interviewer &&
              item.status === 'COMPLETED' &&
              !rows.length && (

                <Form
                  fields={[
                    f('technicalRating', 'number', {
                      min: 1,
                      max: 5
                    }),

                    f('communicationRating', 'number', {
                      min: 1,
                      max: 5
                    }),

                    f('strengths'),
                    f('improvementAreas'),
                    f('comments'),

                    select('recommendation', [
                      'STRONG_YES',
                      'YES',
                      'HOLD',
                      'NO'
                    ])
                  ]}

                  submit={b =>
                    post(
                      `/interview-feedback/${item.interviewId}`,
                      b
                    )
                  }

                  after={() => { state.reload(); onSubmitted?.() }}
                  label="Submit feedback"
                />

              )}

          </>
        )}
      </Result>

    </div>
  )
}

function InterviewCard({
  item,
  staff,
  interviewer,
  reload,
  people,
  feedbackOnly = false
}) {

  const [expanded, setExpanded] = useState(feedbackOnly)

  const active = [
    'SCHEDULED',
    'RESCHEDULED'
  ].includes(item.status)

  return (
    <article className="bg-white border border-border rounded-xl p-4 space-y-3">

      <div className="flex flex-wrap justify-between gap-2">

        <strong className="text-midnight">
          {item.candidateName ||
            item.jobTitle ||
            `Application #${item.applicationId}`}
        </strong>

        <Status value={item.status} />

      </div>

      <p className="flex items-center gap-2 text-sm">

        <CalendarDays size={16} />

        {new Date(item.scheduledAt).toLocaleString()}

        <Clock size={16} />

        {item.durationMinutes} min

      </p>

      {item.interviewerId && (

        <p className="text-sm">

          Interviewer: {
            people.find(
              p => p.id === item.interviewerId
            )?.name || `#${item.interviewerId}`
          }

        </p>

      )}

      {active &&
        /^https?:\/\//i.test(item.meetingLink || '') && (

          <a
            className="inline-flex gap-2 text-midnight underline"
            href={item.meetingLink}
            target="_blank"
            rel="noreferrer"
          >

            <Video size={18} />

            Join meeting

          </a>

        )}

      {active && <Action run={()=>downloadCalendar(item.interviewId)}>Add to calendar (.ics)</Action>}
      {active && !staff && !interviewer && <Form fields={[{name:'reason',label:'Request a different time'}]} submit={b=>post('/recruitment/reschedule/'+item.interviewId,b)} after={reload} label='Request reschedule'/>}
      {(staff || interviewer) && (

        <div>

          <button
            className="text-sm underline text-midnight"
            onClick={() => setExpanded(v => !v)}
          >

            {expanded
              ? 'Hide details'
              : interviewer && active ? 'Prepare for interview' : 'Manage / view feedback'}

          </button>

          {expanded && (

            <div className="mt-3 space-y-4">

              {staff && active && (

                <>

                  <Form
                    fields={[
                      select('status', [
                        'COMPLETED',
                        'CANCELLED'
                      ])
                    ]}

                    submit={b =>
                      patch(
                        `/interviews/${item.interviewId}/status`,
                        b
                      )
                    }

                    after={reload}
                    label="Update status"
                  />

                  <Form
                    fields={[
                      f('scheduledAt', 'datetime-local', {
                        min: future()
                      })
                    ]}

                    submit={b =>
                      patch(
                        `/interviews/${item.interviewId}/reschedule`,
                        b
                      )
                    }

                    after={reload}
                    label="Reschedule"
                  />

                  <Form
                    fields={[
                      select(
                        'interviewerId',
                        people.map(p => ({
                          value: p.id,
                          label: p.name
                        }))
                      )
                    ]}

                    submit={b =>
                      patch(
                        `/interviews/${item.interviewId}/interviewer?interviewerId=${b.interviewerId}`
                      )
                    }

                    after={reload}
                    label="Change interviewer"
                  />

                </>

              )}

              {interviewer && active && (

                <InterviewQuestions
                  key={item.interviewId}
                  interviewId={item.interviewId}
                />

              )}

              <Feedback
                item={item}
                interviewer={interviewer}
                staff={staff}
              />

            </div>

          )}

        </div>

      )}

    </article>
  )
}

export default function Interviews({
  user,
  applicationId,
  feedbackOnly = false
}) {

  const staff = [
    'ADMIN',
    'RECRUITER'
  ].includes(user.role)

  const interviewer = user.role === 'INTERVIEWER'

  const [job, setJob] = useState('')
  const [filter, setFilter] = useState(feedbackOnly ? 'COMPLETED' : 'ALL')
  const [day, setDay] = useState('')

  const [month, setMonth] = useState(
    () => new Date(
      new Date().getFullYear(),
      new Date().getMonth(),
      1
    )
  )

  const jobs = useLoad(
    () => staff && !applicationId
      ? get('/jobs')
      : Promise.resolve([]),

    [staff, applicationId]
  )

  const people = useLoad(
    () => staff
      ? get('/users/interviewers')
      : Promise.resolve([]),

    [staff]
  )

  const apps = useLoad(

    () => applicationId || interviewer
      ? Promise.resolve([])
      : staff
        ? job
          ? get(`/applications/job/${job}`)
          : Promise.resolve([])
        : get('/applications'),

    [applicationId, interviewer, staff, job]
  )

  const state = useLoad(async () => {

    if (interviewer) {
      return get('/interviews/me')
    }

    if (applicationId) {
      return get(
        `/interviews/application/${applicationId}`
      )
    }

    if (!apps.data) {
      return []
    }

    return (
      await Promise.all(

        apps.data.map(async a =>

          (
            await get(
              `/interviews/application/${a.applicationId}`
            )
          ).map(x => ({
            ...x,
            candidateName: a.candidateName,
            jobTitle: a.jobTitle
          }))

        )

      )
    ).flat()

  }, [interviewer, applicationId, apps.data])

  const all = (state.data || []).filter(i => !feedbackOnly || i.status === 'COMPLETED')

  const filtered = all.filter(
    x => filter === 'ALL' || x.status === filter
  )

  const offset = new Date(
    month.getFullYear(),
    month.getMonth(),
    1
  ).getDay()

  const days = new Date(
    month.getFullYear(),
    month.getMonth() + 1,
    0
  ).getDate()

  const [chosen, setChosen] = useState('')

  return (
    <div className="space-y-5">

      {staff && !applicationId && (

        <Panel title="Job opening">

          <Result state={jobs}>

            {rows => (

              <select
                className={`${field} max-w-xl`}
                aria-label="Job opening"
                value={job}

                onChange={e => {
                  setJob(e.target.value)
                  setChosen('')
                  setDay('')
                }}
              >

                <option value="">
                  Choose a job
                </option>

                {rows.map(j => (

                  <option key={j.id} value={j.id}>
                    {j.title}
                  </option>

                ))}

              </select>

            )}

          </Result>

        </Panel>

      )}

      {apps.error && (
        <p role="alert">{apps.error}</p>
      )}

      {staff && !feedbackOnly && (
        <Result state={people}>
          {rows => <InterviewerAvailability people={rows} refreshKey={state.data} />}
        </Result>
      )}

      {staff && (applicationId || job) && (

        <Panel title="Schedule interview">

          <Result state={people}>

            {rows => (

              <>

                {!applicationId && (

                  <Result state={apps}>

                    {items => (

                      <select
                        className={field}
                        value={chosen}
                        onChange={e =>
                          setChosen(e.target.value)
                        }
                      >

                        <option value="">
                          Select applicant
                        </option>

                        {items.map(a => (

                          <option
                            key={a.applicationId}
                            value={a.applicationId}
                          >

                            {a.candidateName}

                          </option>

                        ))}

                      </select>

                    )}

                  </Result>

                )}

                {(applicationId || chosen) && (

                  <><SmartScheduling key={applicationId || chosen} applicationId={applicationId || chosen} people={rows}/>
                  <Form

                    key={applicationId || chosen}

                    fields={[

                      f('scheduledAt', 'datetime-local', {
                        min: future()
                      }),

                      f('durationMinutes', 'number', {
                        min: 1,
                        defaultValue: 30
                      }),

                      f('meetingLink', 'url', {
                        required: false
                      }),

                      select(
                        'interviewerId',
                        rows.map(p => ({
                          value: p.id,
                          label: p.name
                        }))
                      )

                    ]}

                    submit={b =>
                      post(
                        `/interviews?applicationId=${applicationId || chosen}`,
                        {
                          ...b,
                          interviewerId: Number(
                            b.interviewerId
                          )
                        }
                      )
                    }

                    after={state.reload}
                    label="Schedule interview"

                  /></>

                )}

              </>

            )}

          </Result>

        </Panel>

      )}

      <div className="grid xl:grid-cols-[minmax(0,1fr)_minmax(0,1.3fr)] gap-5 items-start">
      <Panel title="Interview calendar">

        <div className="flex items-center justify-between">

          <button
            aria-label="Previous month"

            onClick={() =>
              setMonth(
                new Date(
                  month.getFullYear(),
                  month.getMonth() - 1,
                  1
                )
              )
            }
          >

            <ChevronLeft />

          </button>

          <strong>

            {month.toLocaleDateString(undefined, {
              month: 'long',
              year: 'numeric'
            })}

          </strong>

          <button
            aria-label="Next month"

            onClick={() =>
              setMonth(
                new Date(
                  month.getFullYear(),
                  month.getMonth() + 1,
                  1
                )
              )
            }
          >

            <ChevronRight />

          </button>

        </div>

        <div className="grid grid-cols-7 gap-1 text-center text-xs">

          {[
            'Sun',
            'Mon',
            'Tue',
            'Wed',
            'Thu',
            'Fri',
            'Sat'
          ].map(d => (

            <strong key={d}>{d}</strong>

          ))}

          {Array.from(
            { length: offset },
            (_, i) => <div key={`empty${i}`} />
          )}

          {Array.from({ length: days }, (_, i) => {

            const key = dayKey(
              new Date(
                month.getFullYear(),
                month.getMonth(),
                i + 1
              )
            )

            const today = key === dayKey(new Date())
            const count = filtered.filter(
              x => x.scheduledAt.startsWith(key)
            ).length

            return (

              <button
                key={key}
                aria-pressed={day === key}
                aria-current={today ? "date" : undefined}

                onClick={() =>
                  setDay(day === key ? '' : key)
                }

                className={`min-h-12 border border-border rounded p-1 ${
                  day === key
                    ? 'bg-midnight text-white'
                    : count ? 'bg-soft-gold text-midnight' : 'bg-ivory'
                } ${today ? 'ring-2 ring-champagne ring-inset font-bold' : ''}`}
              >

                <span>{i + 1}</span>

                {count > 0 && (

                  <span className="block text-xs font-bold">

                    {count} interview{count === 1 ? '' : 's'}

                  </span>

                )}

              </button>

            )
          })}

        </div>

        <div className="mt-3 flex flex-wrap gap-4 text-xs text-muted">
          <span>Gold: interviews on date</span>
          <span>Outlined: today</span>
          <span>Navy: selected date</span>
        </div>
      </Panel>

      <Panel title={
        day
          ? `Interviews on ${day}`
          : 'All interviews'
      }>

        <div className="flex flex-wrap gap-2">

          <select aria-label="Interview status"
            className={field}
            value={filter}
            onChange={e => setFilter(e.target.value)}
          >

            {[
              'ALL',
              'SCHEDULED',
              'RESCHEDULED',
              'COMPLETED',
              'CANCELLED'
            ].map(s => (

              <option key={s} value={s}>{s === "ALL" ? "All statuses" : s.charAt(0) + s.slice(1).toLowerCase()}</option>

            ))}

          </select>

          {day && (

            <button
              className={btn}
              onClick={() => setDay('')}
            >

              Clear date

            </button>

          )}

        </div>

        {staff && !applicationId && !job ? (
          <div className="py-10 text-center text-muted"><CalendarDays className="mx-auto mb-3 text-champagne" size={32}/><p className="font-medium text-midnight">Choose a job to get started</p><p className="text-sm mt-1">Select a job opening above to view or schedule interviews.</p></div>
        ) : apps.loading ? (

          <p>Loading applications…</p>

        ) : (

          <Result state={state}>

            {() => {

              const items = filtered
                .filter(
                  x => !day ||
                    x.scheduledAt.startsWith(day)
                )
                .sort(
                  (a, b) =>
                    a.scheduledAt.localeCompare(
                      b.scheduledAt
                    )
                )

              return items.length ? (

                items.map(x => (

                  <InterviewCard
                    key={x.interviewId}
                    item={x}
                    staff={staff}
                    interviewer={interviewer}
                    reload={state.reload}
                    people={people.data || []}
                    feedbackOnly={feedbackOnly}
                  />

                ))

              ) : (

                <div className="py-10 text-center text-muted"><CalendarDays className="mx-auto mb-3 text-champagne" size={32}/><p>No interviews found.</p><p className="text-sm mt-1">{interviewer ? "Assigned interviews will appear here." : day || filter !== "ALL" ? "Try another date or status." : "Scheduled interviews will appear here."}</p></div>

              )
            }}

          </Result>

        )}

      </Panel>
      </div>
      {(applicationId || chosen) && !interviewer && <ApplicationHistory applicationId={applicationId || chosen} staff={staff} refreshKey={state.data}/>}
    </div>
  )
}
