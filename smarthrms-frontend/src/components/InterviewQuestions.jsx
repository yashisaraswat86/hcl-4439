
import { useState } from 'react'
import { Sparkles, LoaderCircle, Copy } from 'lucide-react'
import { api, errorText } from '../api/axios'
import { field } from './UI'

export default function InterviewQuestions({ interviewId }) {

  const [difficulty, setDifficulty] = useState('MEDIUM')
  const [questionCount, setQuestionCount] = useState(5)
  const [questions, setQuestions] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [copied, setCopied] = useState(false)

  async function generateQuestions() {

    if (loading) return

    setLoading(true)
    setError('')
    setCopied(false)

    try {

      const response = await api.post(
        `/ai/interview-questions/${interviewId}`,
        {
          difficulty,
          questionCount: Number(questionCount)
        }
      )

      setQuestions(response.data.questions)

    } catch (err) {

      setError(errorText(err))

    } finally {

      setLoading(false)
    }
  }

  async function copyQuestions() {

    try {

      await navigator.clipboard.writeText(questions)
      setCopied(true)

    } catch {

      setError('Unable to copy questions.')
    }
  }

  return (
    <section className="space-y-4">

      <div className="rounded-xl bg-soft-gold p-5 space-y-4">

        <div className="flex items-center gap-2">

          <Sparkles className="text-champagne-dark" />

          <h3 className="font-bold text-midnight">
            AI Interview Questions
          </h3>

        </div>

        <p className="text-sm text-muted">
          Generate role-specific questions and expected
          answers using Google Gemini.
        </p>

        <div className="grid sm:grid-cols-2 gap-4">

          <label className="space-y-2">

            <span className="text-sm font-medium">
              Difficulty level
            </span>

            <select
              className={field}
              value={difficulty}
              disabled={loading}
              onChange={e => setDifficulty(e.target.value)}
            >
              <option value="EASY">Easy</option>
              <option value="MEDIUM">Medium</option>
              <option value="HARD">Hard</option>
            </select>

          </label>

          <label className="space-y-2">

            <span className="text-sm font-medium">
              Number of questions
            </span>

            <select
              className={field}
              value={questionCount}
              disabled={loading}
              onChange={e =>
                setQuestionCount(Number(e.target.value))
              }
            >

              {[3, 5, 7, 10].map(n => (
                <option key={n} value={n}>
                  {n} questions
                </option>
              ))}

            </select>

          </label>

        </div>

        <button
          type="button"
          disabled={loading}
          onClick={generateQuestions}
          className="flex items-center gap-2 rounded-lg
                     bg-midnight text-white px-4 py-3
                     text-sm disabled:opacity-50"
        >

          {loading
            ? <LoaderCircle size={17}
                className="animate-spin" />
            : <Sparkles size={17} />
          }

          {loading
            ? 'Generating questions...'
            : questions
              ? 'Regenerate Questions'
              : 'Generate Questions'
          }

        </button>

      </div>

      {error && (
        <p role="alert"
           className="rounded-lg bg-red-50 p-3 text-red-700">
          {error}
        </p>
      )}

      {questions && (

        <div className="rounded-xl border border-border
                        bg-white p-5 space-y-4">

          <div className="flex flex-wrap items-center
                          justify-between gap-3">

            <h3 className="font-bold text-midnight">
              Generated Interview Questions
            </h3>

            <button
              type="button"
              onClick={copyQuestions}
              className="flex items-center gap-2 border
                         border-border rounded-lg px-3 py-2
                         text-sm"
            >

              <Copy size={15} />

              {copied ? 'Copied!' : 'Copy Questions'}

            </button>

          </div>

          <div className="whitespace-pre-wrap text-sm
                          leading-7 text-slate-text">

            {questions}

          </div>

          <p className="border-t border-border pt-3
                        text-xs text-muted">

            AI-generated questions and answers should
            be reviewed before conducting an interview.

          </p>

        </div>

      )}

    </section>
  )
}
