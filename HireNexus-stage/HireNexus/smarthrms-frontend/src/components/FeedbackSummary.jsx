
import { useState } from 'react'

import {
  Sparkles,
  LoaderCircle,
  Code2,
  MessageSquare,
  Copy
} from 'lucide-react'

import { api, errorText } from '../api/axios'

export default function FeedbackSummary({ interviewId }) {

  const [summary, setSummary] = useState(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [copied, setCopied] = useState(false)

  async function generateSummary() {

    if (loading) return

    setLoading(true)
    setError('')
    setCopied(false)

    try {

      const response = await api.post(
        `/ai/feedback-summary/${interviewId}`
      )

      setSummary(response.data)

    } catch (err) {

      setError(errorText(err))

    } finally {

      setLoading(false)
    }
  }

  async function copySummary() {

    try {

      await navigator.clipboard.writeText(summary.summary)

      setCopied(true)

    } catch {

      setError('Unable to copy summary.')
    }
  }

  return (
    <section className="space-y-4">

      <div className="rounded-xl bg-soft-gold p-5 space-y-4">

        <div className="flex items-center gap-2">

          <Sparkles className="text-champagne-dark" />

          <h3 className="font-bold text-midnight">
            AI Feedback Summary
          </h3>

        </div>

        <p className="text-sm text-muted">

          Summarize submitted interview feedback into
          technical strengths, communication skills
          and areas for improvement.

        </p>

        <p className="text-xs text-muted">
          Use synthetic feedback during development.
          Written feedback is sent to Google Gemini.
        </p>

        <button
          type="button"
          disabled={loading}
          onClick={generateSummary}
          className="flex items-center gap-2 rounded-lg
                     bg-midnight text-white px-4 py-3
                     text-sm disabled:opacity-50"
        >

          {loading
            ? <LoaderCircle
                size={17}
                className="animate-spin"
              />
            : <Sparkles size={17} />
          }

          {loading
            ? 'Generating summary...'
            : summary
              ? 'Regenerate Summary'
              : 'Generate AI Summary'
          }

        </button>

      </div>

      {error && (

        <p
          role="alert"
          className="rounded-lg bg-red-50 p-3 text-red-700"
        >
          {error}
        </p>

      )}

      {summary && (

        <>

          <div className="grid sm:grid-cols-2 gap-4">

            <div className="rounded-xl border border-border
                            bg-white p-4 space-y-3">

              <div className="flex items-center gap-2
                              text-muted text-sm">

                <Code2 size={18} />

                Technical Rating

              </div>

              <p className="text-3xl font-bold text-midnight">

                {summary.averageTechnicalRating.toFixed(1)}

                <span className="text-sm text-muted">
                  /5
                </span>

              </p>

              <div className="h-2 rounded-full bg-gray-200">

                <div
                  className="h-2 rounded-full bg-champagne"
                  style={{
                    width: `${summary.averageTechnicalRating * 20}%`
                  }}
                />

              </div>

            </div>

            <div className="rounded-xl border border-border
                            bg-white p-4 space-y-3">

              <div className="flex items-center gap-2
                              text-muted text-sm">

                <MessageSquare size={18} />

                Communication Rating

              </div>

              <p className="text-3xl font-bold text-midnight">

                {summary.averageCommunicationRating.toFixed(1)}

                <span className="text-sm text-muted">
                  /5
                </span>

              </p>

              <div className="h-2 rounded-full bg-gray-200">

                <div
                  className="h-2 rounded-full bg-champagne"
                  style={{
                    width: `${summary.averageCommunicationRating * 20}%`
                  }}
                />

              </div>

            </div>

          </div>

          <div className="rounded-xl border border-border
                          bg-white p-5 space-y-4">

            <div className="flex flex-wrap items-center
                            justify-between gap-3">

              <div>

                <h3 className="font-bold text-midnight">
                  Interview Feedback Summary
                </h3>

                <p className="text-xs text-muted">

                  Based on {summary.feedbackCount}
                  {' '}feedback record(s)

                </p>

              </div>

              <button
                type="button"
                onClick={copySummary}
                className="flex items-center gap-2 border
                           border-border rounded-lg
                           px-3 py-2 text-sm"
              >

                <Copy size={15} />

                {copied ? 'Copied!' : 'Copy Summary'}

              </button>

            </div>

            <div className="whitespace-pre-wrap text-sm
                            leading-7 text-slate-text">

              {summary.summary}

            </div>

            <p className="border-t border-border pt-3
                          text-xs text-muted">

              AI-generated summary. Review the original
              interviewer feedback before making decisions.

            </p>

          </div>

        </>

      )}

    </section>
  )
}
