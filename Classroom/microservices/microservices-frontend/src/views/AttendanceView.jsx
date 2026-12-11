import { useState } from 'react'
import { getEmployeeById, getMonthlyAttendance, markAttendance } from '../api/hrmsApi'
import { IconCalendar, IconSearch } from '../components/Icons'
import { getMonthName, MONTHS, todayDateInput } from '../utils/formatters'

export function AttendanceView({ activeEmpId, onSelectEmpId, onRememberEmployee, notify }) {
  const today = todayDateInput()
  const now = new Date()

  const [markForm, setMarkForm] = useState({
    empId: null,
    attendancedate: today,
    inTime: `${today}T09:30`,
    outTime: `${today}T18:30`,
    comment: 'Regular shift',
  })
  const [submittingMark, setSubmittingMark] = useState(false)
  const [markFeedback, setMarkFeedback] = useState(null)

  const [summaryQuery, setSummaryQuery] = useState({
    empId: null,
    month: now.getMonth() + 1,
    year: now.getFullYear(),
    workingDaysRef: 22,
  })
  const [loadingSummary, setLoadingSummary] = useState(false)
  const [summaryData, setSummaryData] = useState(null)
  const [summaryError, setSummaryError] = useState('')

  const effectiveMarkEmpId = markForm.empId ?? activeEmpId ?? ''
  const effectiveSummaryEmpId = summaryQuery.empId ?? activeEmpId ?? ''

  function handleDateChange(newDate) {
    const inPart = markForm.inTime?.split('T')[1] || '09:30'
    const outPart = markForm.outTime?.split('T')[1] || '18:30'
    setMarkForm({
      ...markForm,
      attendancedate: newDate,
      inTime: newDate ? `${newDate}T${inPart}` : '',
      outTime: newDate ? `${newDate}T${outPart}` : '',
    })
  }

  async function handleMarkAttendance(e) {
    e.preventDefault()
    const empId = String(effectiveMarkEmpId || '').trim()
    if (!empId || !markForm.attendancedate) {
      notify('error', 'Missing details', 'Employee ID and Date are required.')
      return
    }

    setSubmittingMark(true)
    setMarkFeedback(null)
    try {
      const existingEmp = await getEmployeeById(empId)
      if (!existingEmp) {
        setMarkFeedback({
          type: 'warning',
          text: `Employee ID ${empId} was not found. Please add the employee first.`,
        })
        notify('error', 'Employee not found', `No employee exists with ID #${empId}.`)
        return
      }

      onRememberEmployee(existingEmp)
      onSelectEmpId(String(existingEmp.empId))

      const res = await markAttendance({ ...markForm, empId })
      const msg = typeof res === 'string' ? res : 'Attendance marked successfully.'
      setMarkFeedback({
        type: 'success',
        text: `${msg} (${existingEmp.empName}, ${markForm.attendancedate})`,
      })
      notify('success', 'Attendance Marked', `${existingEmp.empName} (#${empId}) on ${markForm.attendancedate}`)

      setSummaryQuery((prev) => ({ ...prev, empId }))
    } catch (err) {
      setMarkFeedback({ type: 'error', text: err.message })
      notify('error', 'Could not mark attendance', err.message)
    } finally {
      setSubmittingMark(false)
    }
  }

  async function handleFetchSummary(e) {
    e.preventDefault()
    const empId = String(effectiveSummaryEmpId || '').trim()
    if (!empId) {
      notify('error', 'Employee ID required', 'Enter an Employee ID to view monthly attendance.')
      return
    }

    setLoadingSummary(true)
    setSummaryError('')
    try {
      const data = await getMonthlyAttendance(empId, summaryQuery.month, summaryQuery.year)
      setSummaryData(data)
      onSelectEmpId(String(data.empId))
      onRememberEmployee({
        empId: data.empId,
        empName: data.empName,
        designation: data.designation,
      })
    } catch (err) {
      setSummaryData(null)
      setSummaryError(err.message || 'Unable to load attendance summary.')
      notify('error', 'Lookup failed', err.message)
    } finally {
      setLoadingSummary(false)
    }
  }

  const attendancePct = summaryData
    ? Math.min(100, Math.round((summaryData.presentDays / Math.max(1, Number(summaryQuery.workingDaysRef || 22))) * 100))
    : 0

  return (
    <div className="grid-2">
      <div className="card">
        <div className="card-header">
          <div>
            <h2 className="card-title">Mark Daily Attendance</h2>
            <p className="card-subtitle">Record check-in and check-out times</p>
          </div>
        </div>

        <form onSubmit={handleMarkAttendance} className="form-grid">
          <div className="form-field">
            <label className="form-label" htmlFor="att-emp-id">
              Employee ID *
            </label>
            <input
              id="att-emp-id"
              type="number"
              className="input"
              placeholder="e.g. 101"
              value={effectiveMarkEmpId}
              onChange={(e) => setMarkForm({ ...markForm, empId: e.target.value })}
              required
            />
          </div>

          <div className="form-field">
            <label className="form-label" htmlFor="att-date">
              Date *
            </label>
            <input
              id="att-date"
              type="date"
              className="input"
              value={markForm.attendancedate}
              onChange={(e) => handleDateChange(e.target.value)}
              required
            />
          </div>

          <div className="form-field">
            <label className="form-label" htmlFor="att-in">
              Check-In Time
            </label>
            <input
              id="att-in"
              type="datetime-local"
              className="input"
              value={markForm.inTime}
              onChange={(e) => setMarkForm({ ...markForm, inTime: e.target.value })}
            />
          </div>

          <div className="form-field">
            <label className="form-label" htmlFor="att-out">
              Check-Out Time
            </label>
            <input
              id="att-out"
              type="datetime-local"
              className="input"
              value={markForm.outTime}
              onChange={(e) => setMarkForm({ ...markForm, outTime: e.target.value })}
            />
          </div>

          <div className="form-field full">
            <label className="form-label" htmlFor="att-comment">
              Note
            </label>
            <input
              id="att-comment"
              type="text"
              className="input"
              placeholder="e.g. Office / Work from home"
              value={markForm.comment}
              onChange={(e) => setMarkForm({ ...markForm, comment: e.target.value })}
            />
          </div>

          {markFeedback && (
            <div className={`form-field full banner banner-${markFeedback.type}`}>
              {markFeedback.text}
            </div>
          )}

          <div className="form-field full">
            <button type="submit" className="btn btn-primary" disabled={submittingMark}>
              <IconCalendar />
              {submittingMark ? 'Saving…' : 'Mark Attendance'}
            </button>
          </div>
        </form>
      </div>

      <div className="card" style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
        <div className="card-header" style={{ marginBottom: 0 }}>
          <div>
            <h2 className="card-title">Monthly Attendance Summary</h2>
            <p className="card-subtitle">Check total present days for a month</p>
          </div>
        </div>

        <form onSubmit={handleFetchSummary} className="form-grid">
          <div className="form-field">
            <label className="form-label" htmlFor="sum-emp-id">
              Employee ID *
            </label>
            <input
              id="sum-emp-id"
              type="number"
              className="input"
              placeholder="e.g. 101"
              value={effectiveSummaryEmpId}
              onChange={(e) => setSummaryQuery({ ...summaryQuery, empId: e.target.value })}
              required
            />
          </div>

          <div className="form-field">
            <label className="form-label" htmlFor="sum-month">
              Month
            </label>
            <select
              id="sum-month"
              className="input"
              value={summaryQuery.month}
              onChange={(e) => setSummaryQuery({ ...summaryQuery, month: Number(e.target.value) })}
            >
              {MONTHS.map((m) => (
                <option key={m.value} value={m.value}>
                  {m.label}
                </option>
              ))}
            </select>
          </div>

          <div className="form-field">
            <label className="form-label" htmlFor="sum-year">
              Year
            </label>
            <input
              id="sum-year"
              type="number"
              className="input"
              min="2000"
              max="2100"
              value={summaryQuery.year}
              onChange={(e) => setSummaryQuery({ ...summaryQuery, year: Number(e.target.value) })}
              required
            />
          </div>

          <div className="form-field">
            <label className="form-label" htmlFor="sum-ref">
              Working Days
            </label>
            <input
              id="sum-ref"
              type="number"
              className="input"
              min="1"
              max="31"
              value={summaryQuery.workingDaysRef}
              onChange={(e) => setSummaryQuery({ ...summaryQuery, workingDaysRef: Number(e.target.value) })}
            />
          </div>

          <div className="form-field full">
            <button type="submit" className="btn btn-primary" disabled={loadingSummary}>
              <IconSearch />
              {loadingSummary ? 'Loading…' : 'View Summary'}
            </button>
          </div>
        </form>

        {summaryError && <div className="banner banner-error">{summaryError}</div>}

        {summaryData ? (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
            <div className="kv-grid">
              <div className="kv-item">
                <div className="kv-key">Employee</div>
                <div className="kv-val">
                  {summaryData.empName} (#{summaryData.empId})
                </div>
              </div>
              <div className="kv-item">
                <div className="kv-key">Designation</div>
                <div className="kv-val">{summaryData.designation || '—'}</div>
              </div>
              <div className="kv-item">
                <div className="kv-key">Month</div>
                <div className="kv-val">
                  {getMonthName(summaryData.month)} {summaryData.year}
                </div>
              </div>
              <div className="kv-item">
                <div className="kv-key">Present Days</div>
                <div className="kv-val" style={{ color: 'var(--emerald)', fontSize: 18 }}>
                  {summaryData.presentDays} days
                </div>
              </div>
            </div>

            <div>
              <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 12.5, marginBottom: 6 }}>
                <span style={{ color: 'var(--text-secondary)', fontWeight: 600 }}>
                  Attendance ({summaryData.presentDays} / {summaryQuery.workingDaysRef} working days)
                </span>
                <span style={{ fontWeight: 700 }}>{attendancePct}%</span>
              </div>
              <div className="progress-track">
                <div className="progress-fill" style={{ width: `${attendancePct}%` }} />
              </div>
            </div>
          </div>
        ) : (
          <div className="empty-state">
            Select an Employee ID, Month, and Year to view attendance.
          </div>
        )}
      </div>
    </div>
  )
}
