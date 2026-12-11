import { useState } from 'react'
import { addEmployee, getEmployeeById } from '../api/hrmsApi'
import { IconSearch, IconUsers } from '../components/Icons'

const INITIAL_FORM = {
  empId: '',
  empName: '',
  designation: '',
  stack: '',
  email: '',
  password: '',
}

export function EmployeesView({
  activeEmpId,
  onSelectEmpId,
  recentEmployees,
  onRememberEmployee,
  onNavigate,
  notify,
}) {
  const [form, setForm] = useState(INITIAL_FORM)
  const [creating, setCreating] = useState(false)

  const [lookupIdDraft, setLookupIdDraft] = useState(null)
  const lookupId = lookupIdDraft ?? activeEmpId ?? ''
  const [searching, setSearching] = useState(false)
  const [foundEmployee, setFoundEmployee] = useState(null)
  const [lookupStatus, setLookupStatus] = useState(null)
  const [lookupMessage, setLookupMessage] = useState('')

  async function handleLookup(targetId = lookupId) {
    const cleanId = String(targetId || '').trim()
    if (!cleanId) {
      notify('error', 'Employee ID required', 'Please enter an Employee ID to search.')
      return
    }
    setSearching(true)
    setLookupStatus(null)
    setLookupMessage('')
    try {
      const emp = await getEmployeeById(cleanId)
      if (!emp) {
        setFoundEmployee(null)
        setLookupStatus('not_found')
        setLookupMessage(`No employee found with ID ${cleanId}.`)
      } else {
        setFoundEmployee(emp)
        setLookupStatus('found')
        onSelectEmpId(String(emp.empId))
        onRememberEmployee(emp)
      }
    } catch (err) {
      setFoundEmployee(null)
      setLookupStatus('error')
      setLookupMessage(err.message || 'Unable to find employee.')
      notify('error', 'Search failed', err.message)
    } finally {
      setSearching(false)
    }
  }

  async function handleCreate(e) {
    e.preventDefault()
    if (!form.empId || !form.empName.trim() || !form.email.trim()) {
      notify('error', 'Missing details', 'Employee ID, Name, and Email are required.')
      return
    }
    setCreating(true)
    try {
      const message = await addEmployee(form)
      const createdEmp = {
        empId: Number(form.empId),
        empName: form.empName.trim(),
        designation: form.designation.trim(),
        stack: form.stack.trim(),
        email: form.email.trim(),
      }
      onRememberEmployee(createdEmp)
      onSelectEmpId(String(createdEmp.empId))
      setLookupIdDraft(String(createdEmp.empId))
      setFoundEmployee(createdEmp)
      setLookupStatus('found')
      setForm(INITIAL_FORM)
      notify('success', 'Employee Added', typeof message === 'string' ? message : 'Employee added successfully.')
    } catch (err) {
      notify('error', 'Could not add employee', err.message)
    } finally {
      setCreating(false)
    }
  }

  return (
    <>
      {recentEmployees.length > 0 && (
        <div className="card" style={{ padding: '14px 18px' }}>
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 12, flexWrap: 'wrap' }}>
            <span className="form-label">Recent Employees</span>
            <div className="chip-row">
              {recentEmployees.map((emp) => (
                <button
                  key={emp.empId}
                  type="button"
                  className={`chip ${String(emp.empId) === String(activeEmpId) ? 'active' : ''}`}
                  onClick={() => {
                    setLookupIdDraft(String(emp.empId))
                    handleLookup(String(emp.empId))
                  }}
                >
                  #{emp.empId} · {emp.empName || 'Employee'}
                </button>
              ))}
            </div>
          </div>
        </div>
      )}

      <div className="grid-2">
        <div className="card">
          <div className="card-header">
            <div>
              <h2 className="card-title">Add Employee</h2>
              <p className="card-subtitle">Create a new employee profile</p>
            </div>
          </div>

          <form onSubmit={handleCreate} className="form-grid">
            <div className="form-field">
              <label className="form-label" htmlFor="emp-id">
                Employee ID *
              </label>
              <input
                id="emp-id"
                type="number"
                className="input"
                placeholder="e.g. 101"
                value={form.empId}
                onChange={(e) => setForm({ ...form, empId: e.target.value })}
                required
              />
            </div>

            <div className="form-field">
              <label className="form-label" htmlFor="emp-name">
                Full Name *
              </label>
              <input
                id="emp-name"
                type="text"
                className="input"
                placeholder="e.g. Aarav Sharma"
                value={form.empName}
                onChange={(e) => setForm({ ...form, empName: e.target.value })}
                required
              />
            </div>

            <div className="form-field">
              <label className="form-label" htmlFor="emp-designation">
                Designation
              </label>
              <input
                id="emp-designation"
                type="text"
                className="input"
                placeholder="e.g. Software Engineer"
                value={form.designation}
                onChange={(e) => setForm({ ...form, designation: e.target.value })}
              />
            </div>

            <div className="form-field">
              <label className="form-label" htmlFor="emp-stack">
                Department / Skill Stack
              </label>
              <input
                id="emp-stack"
                type="text"
                className="input"
                placeholder="e.g. Java / Spring Boot / React"
                value={form.stack}
                onChange={(e) => setForm({ ...form, stack: e.target.value })}
              />
            </div>

            <div className="form-field">
              <label className="form-label" htmlFor="emp-email">
                Email Address *
              </label>
              <input
                id="emp-email"
                type="email"
                className="input"
                placeholder="aarav@company.com"
                value={form.email}
                onChange={(e) => setForm({ ...form, email: e.target.value })}
                required
              />
            </div>

            <div className="form-field">
              <label className="form-label" htmlFor="emp-password">
                Password
              </label>
              <input
                id="emp-password"
                type="password"
                className="input"
                placeholder="Set password"
                value={form.password}
                onChange={(e) => setForm({ ...form, password: e.target.value })}
              />
            </div>

            <div className="form-field full" style={{ marginTop: 4 }}>
              <button type="submit" className="btn btn-primary" disabled={creating}>
                <IconUsers />
                {creating ? 'Saving…' : 'Add Employee'}
              </button>
            </div>
          </form>
        </div>

        <div className="card" style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
          <div className="card-header" style={{ marginBottom: 0 }}>
            <div>
              <h2 className="card-title">Find Employee</h2>
              <p className="card-subtitle">Look up employee details by ID</p>
            </div>
          </div>

          <form
            onSubmit={(e) => {
              e.preventDefault()
              handleLookup()
            }}
            className="input-row"
          >
            <input
              type="number"
              className="input"
              placeholder="Enter Employee ID (e.g. 101)"
              value={lookupId}
              onChange={(e) => setLookupIdDraft(e.target.value)}
            />
            <button type="submit" className="btn btn-primary" disabled={searching}>
              <IconSearch />
              {searching ? 'Searching…' : 'Search'}
            </button>
          </form>

          {lookupStatus === 'not_found' && (
            <div className="banner banner-warning">{lookupMessage}</div>
          )}

          {lookupStatus === 'error' && (
            <div className="banner banner-error">{lookupMessage}</div>
          )}

          {foundEmployee ? (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: 8 }}>
                <div>
                  <div style={{ fontSize: 18, fontWeight: 700 }}>{foundEmployee.empName}</div>
                  <div style={{ fontSize: 13, color: 'var(--text-secondary)' }}>
                    {foundEmployee.designation || 'No designation'}
                  </div>
                </div>
                <span className="badge badge-success">ID #{foundEmployee.empId}</span>
              </div>

              <div className="kv-grid">
                <div className="kv-item">
                  <div className="kv-key">Employee ID</div>
                  <div className="kv-val">{foundEmployee.empId}</div>
                </div>
                <div className="kv-item">
                  <div className="kv-key">Skill Stack</div>
                  <div className="kv-val">{foundEmployee.stack || '—'}</div>
                </div>
                <div className="kv-item" style={{ gridColumn: '1 / -1' }}>
                  <div className="kv-key">Email</div>
                  <div className="kv-val">{foundEmployee.email || '—'}</div>
                </div>
              </div>

              <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={() => onNavigate('attendance')}
                >
                  Mark Attendance →
                </button>
                <button
                  type="button"
                  className="btn btn-soft btn-sm"
                  onClick={() => onNavigate('payroll')}
                >
                  Open Payroll →
                </button>
              </div>
            </div>
          ) : (
            <div className="empty-state">
              Enter an Employee ID above to view their profile.
            </div>
          )}
        </div>
      </div>
    </>
  )
}
