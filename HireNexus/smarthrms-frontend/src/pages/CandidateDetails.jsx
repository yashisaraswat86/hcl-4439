
import { useEffect, useState } from 'react'
import {
  Search,
  FileText,
  Mail,
  CalendarDays,
  Briefcase, CheckCircle2, Circle, UserRound
} from 'lucide-react'

import { api, download, errorText } from '../api/axios'
import { Action, Status, field, Result } from '../components/UI'
import ResumeAnalysis from '../components/ResumeAnalysis'

export function CandidateList({ state, chosen, onChoose, staff }) {

  const [query, setQuery] = useState('')
  const [status, setStatus] = useState('')

  return (
    <section className="bg-white border border-border rounded-xl p-4 space-y-4">

      <h2 className="font-heading font-bold text-midnight">
        {staff ? 'Applicants' : 'My applications'}
      </h2>

      <div className="relative">
        <Search
          size={17}
          className="absolute left-3 top-3 text-muted"
        />

        <input
          aria-label="Search applications"
          className={`${field} pl-9`}
          placeholder="Search applications"
          value={query}
          onChange={e => setQuery(e.target.value)}
        />
      </div>

      <select
        aria-label="Filter status"
        className={field}
        value={status}
        onChange={e => setStatus(e.target.value)}
      >
        <option value="">All statuses</option>

        {[...new Set((state.data || []).map(a => a.status))]
          .map(s => (
            <option key={s}>{s}</option>
          ))}
      </select>

      <Result state={state}>
        {items => {

          const filtered = items.filter(a =>
            (!status || a.status === status) &&
            [a.candidateName, a.jobTitle, a.candidateEmail, a.skills]
              .join(' ')
              .toLowerCase()
              .includes(query.toLowerCase())
          )

          return (
            <div className="space-y-2">

              <p className="text-xs text-muted">
                {filtered.length} applications
              </p>

              {filtered.map(a => (
                <button
                  key={a.applicationId}
                  onClick={() => onChoose(a.applicationId)}
                  aria-pressed={chosen === a.applicationId}
                  className={`w-full text-left rounded-xl border p-4 space-y-2 transition-colors ${
                    chosen === a.applicationId
                      ? 'bg-soft-gold border-champagne'
                      : 'border-border hover:bg-ivory'
                  }`}
                >
                  <div className="flex gap-3 items-center">

                    <span className="bg-ivory rounded-full p-2 text-midnight">
                      {staff ? <UserRound size={19} /> : <Briefcase size={19} />}
                    </span>

                    <div className="min-w-0">

                      <p className="font-semibold break-words">
                        {staff ? (a.candidateName || a.jobTitle) : a.jobTitle}
                      </p>

                      <p className="text-xs text-muted truncate">
                        {staff ? (a.candidateEmail || a.jobTitle) : a.appliedAt ? `Applied ${new Date(a.appliedAt).toLocaleDateString()}` : "Application submitted"}
                      </p>

                    </div>

                  </div>

                  <Status value={a.status} />

                </button>
              ))}

              {!filtered.length && (
                <p className="text-muted text-sm">
                  No matching applications.
                </p>
              )}

            </div>
          )
        }}
      </Result>

    </section>
  )
}

function Resume({ id }) {

  const [url, setUrl] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  useEffect(() => {

    let active = true, objectUrl

    const controller = new AbortController()


    api.get(`/applications/${id}/resume`, {
      responseType: 'blob',
      signal: controller.signal
    })
      .then(({ data }) => {

        if (active) {
          objectUrl = URL.createObjectURL(data)
          setUrl(objectUrl)
        }

      })
      .catch(e => {

        if (active) setError(errorText(e))

      })
      .finally(() => {

        if (active) setLoading(false)

      })

    return () => {
      active = false
      controller.abort()

      if (objectUrl) URL.revokeObjectURL(objectUrl)
    }

  }, [id])

  return (
    <div className="space-y-3">

      <Action run={() => download(`/applications/${id}/resume`)}>
        Download PDF
      </Action>

      {loading ? (
        <p>Loading resume…</p>
      ) : error ? (
        <p role="alert" className="text-red-700">
          {error}
        </p>
      ) : (
        <iframe
          title="Candidate resume PDF"
          src={url}
          className="w-full h-[650px] border border-border rounded-lg"
        />
      )}

    </div>
  )
}

export default function CandidateDetails({
  application: a,
  user,
  mode,
  profile,
  interviews,
  offer
}) {

  const staff = user.role !== 'CANDIDATE'

  const canResume =
    user.role === 'RECRUITER' && a.resumeUploaded

  const tabs = [
    staff ? 'Profile' : 'Progress',
    ...(canResume ? ['Resume', 'AI Analysis'] : []),
    ...(staff && mode !== 'offers' ? ['Interviews'] : []),
    ...(staff && mode !== 'interviews' ? ['Offers'] : [])
  ]

  const [tab, setTab] = useState(
    mode === 'offers'
      ? 'Offers'
      : mode === 'interviews'
        ? 'Interviews'
        : staff ? 'Profile' : 'Progress'
  )

  const stages = [
    'APPLIED',
    'SHORTLISTED',
    'INTERVIEW',
    'SELECTED',
    'HIRED'
  ]

  const index = stages.indexOf(a.status)

  return (
    <section className="bg-white border border-border rounded-xl overflow-hidden">

      <header className="p-5 bg-gradient-to-r from-ivory to-white border-b border-border">

        <div className="flex flex-wrap items-center gap-4">

          <div className="w-14 h-14 rounded-full bg-midnight text-white flex items-center justify-center text-xl font-bold">

            {(a.candidateName || a.jobTitle || '?')
              .split(' ')
              .slice(0, 2)
              .map(x => x[0])
              .join('')}

          </div>

          <div className="flex-1 min-w-0">

            <h2 className="text-xl font-bold text-midnight break-words">
              {staff ? (a.candidateName || a.jobTitle) : a.jobTitle}
            </h2>

            <p className="text-sm text-muted">
              {staff ? a.jobTitle : "Job application"}
            </p>

          </div>

          <Status value={a.status} />

        </div>

        <div className="flex flex-wrap gap-4 mt-4 text-sm text-muted">

          {a.candidateEmail && (
            <span className="flex gap-2 items-center break-all">
              <Mail size={15} />
              {a.candidateEmail}
            </span>
          )}

          {a.appliedAt && (
            <span className="flex gap-2 items-center">
              <CalendarDays size={15} />
              Applied {new Date(a.appliedAt).toLocaleDateString()}
            </span>
          )}

        </div>

      </header>

      <nav
        className="flex overflow-x-auto border-b border-border px-4 gap-5"
        aria-label="Application details"
      >

        {tabs.map(t => (
          <button
            key={t}
            onClick={() => setTab(t)}
            className={`py-3 whitespace-nowrap text-sm border-b-2 ${
              tab === t
                ? 'border-champagne text-midnight font-semibold'
                : 'border-transparent text-muted'
            }`}
          >
            {t}
          </button>
        ))}

      </nav>

      <div className="p-5 space-y-5">

        {(tab === 'Profile' || tab === 'Progress') && (
          <>

            <div>

              <h3 className="font-bold text-midnight mb-3">
                Recruitment progress
              </h3>

              {index < 0 ? (
                <Status value={a.status} />
              ) : (
                <ol className="space-y-3">
                  {stages.map((stage, i) => <li key={stage} className="flex items-center gap-3 text-sm">
                    {i < index ? <CheckCircle2 className="text-green-700" size={20}/> : <Circle className={i === index ? 'text-champagne-dark' : 'text-muted'} size={20}/>}
                    <span className={i === index ? 'font-bold text-midnight' : 'text-muted'}>{stage.charAt(0)+stage.slice(1).toLowerCase()}</span>
                    {i === index && <span className="text-xs bg-soft-gold rounded-full px-2 py-1">Current stage</span>}
                  </li>)}
                </ol>
              )}

              <p className="text-xs text-muted mt-2">
                Current stage, not a historical audit log.
              </p>

            </div>

            {staff && (
              <div>

                <h3 className="font-bold text-midnight mb-2">
                  Technical skills
                </h3>

                <div className="flex flex-wrap gap-2">

                  {a.skills ? (
                    a.skills
                      .split(/[,;\n]+/)
                      .filter(s => s.trim())
                      .map((s, i) => (
                        <span
                          key={i}
                          className="bg-soft-gold text-midnight rounded-md px-3 py-1 text-sm"
                        >
                          {s.trim()}
                        </span>
                      ))
                  ) : (
                    <p className="text-muted text-sm">
                      No skills provided.
                    </p>
                  )}

                </div>

                <p className="flex items-center gap-2 text-sm mt-4">

                  <FileText size={17} />

                  {a.resumeUploaded
                    ? 'Resume uploaded'
                    : 'No resume uploaded'}

                </p>

              </div>
            )}

            {profile}
            {!staff && interviews}

          </>
        )}

        {tab === 'Resume' && canResume && (
          <Resume key={a.applicationId} id={a.applicationId} />
        )}

        {tab === 'AI Analysis' && canResume && (
          <ResumeAnalysis
            key={a.applicationId}
            applicationId={a.applicationId}
          />
        )}

        {tab === 'Interviews' && interviews}

        {tab === 'Offers' && offer}

      </div>

    </section>
  )
}
