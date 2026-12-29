import {EvidenceHistory} from './EvidenceHistory'

import { useState } from 'react'
import { Sparkles, LoaderCircle } from 'lucide-react'
import { api, errorText } from '../api/axios'

export default function ResumeAnalysis({ applicationId }) {

  const [analysis, setAnalysis] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  async function generateAnalysis() {

    if (loading) return

    setLoading(true)
    setError('')

    try {

      const response = await api.post(
        `/ai/resume-analysis/${applicationId}`
      )

      setAnalysis(response.data.analysis)

    } catch (err) {

      setError(errorText(err))

    } finally {

      setLoading(false)
    }
  }

  return (
    <section className="space-y-5">
      <EvidenceHistory applicationId={applicationId}/>

      <div className="rounded-xl bg-soft-gold p-5">

        <div className="flex items-center gap-2">
          <Sparkles className="text-champagne-dark" />
          <h2 className="font-bold text-midnight">
            AI Resume Analysis
          </h2>
        </div>

        <p className="mt-2 text-sm text-muted">
          Compare resume evidence with job requirements
          using Google Gemini.
        </p>

        <p className="mt-2 text-xs text-muted">
          Development use: synthetic resumes only.
          AI output must be independently reviewed.
        </p>

        <button
          type="button"
          disabled={loading}
          onClick={generateAnalysis}
          className="mt-4 flex items-center gap-2 rounded-lg
                     bg-midnight px-4 py-3 text-sm text-white
                     disabled:opacity-50"
        >
          {loading
            ? <LoaderCircle size={17}
                className="animate-spin" />
            : <Sparkles size={17} />
          }

          {loading
            ? 'Analyzing resume...'
            : analysis
              ? 'Regenerate Analysis'
              : 'Analyze Resume'
          }
        </button>

      </div>

      {error && (
        <div className="rounded-lg bg-red-50 p-4
                        text-sm text-red-700">
          {error}
        </div>
      )}

      {analysis && (
        <div className="rounded-xl border border-border
                        bg-white p-5">

          <h3 className="mb-4 font-bold text-midnight">
            Analysis Results
          </h3>

          <div className="whitespace-pre-wrap text-sm
                          leading-7 text-slate-text">
            {analysis}
          </div>

          <p className="mt-5 border-t border-border
                        pt-3 text-xs text-muted">
            AI-generated insights may contain errors.
            Verify against the original resume.
          </p>

        </div>
      )}

    </section>
  )
}
