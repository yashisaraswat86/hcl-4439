import { useState } from 'react'
import {
  addSalaryStructure,
  calculateSalaryFromAttendance,
  calculateSalaryManual,
  getEmployeeById,
  getPayrollHistory,
  getSalaryStructure,
} from '../api/hrmsApi'
import { IconPrinter, IconSearch, IconWallet } from '../components/Icons'
import { PayslipModal } from '../components/PayslipModal'
import { formatCurrency, formatDateTime, getMonthName, MONTHS } from '../utils/formatters'

export function PayrollView({ activeEmpId, onSelectEmpId, recentEmployees, notify }) {
  const now = new Date()

  const [structForm, setStructForm] = useState({
    employeeId: null,
    basicSalary: '40000',
    hra: '15000',
    otherAllowance: '5000',
    pf: '1800',
    esi: '750',
  })
  const [savingStruct, setSavingStruct] = useState(false)
  const [lookupStructIdDraft, setLookupStructIdDraft] = useState(null)
  const [loadingStruct, setLoadingStruct] = useState(false)
  const [loadedStructure, setLoadedStructure] = useState(null)
  const [structError, setStructError] = useState('')

  const [calcMode, setCalcMode] = useState('auto')
  const [calcForm, setCalcForm] = useState({
    employeeId: null,
    month: now.getMonth() + 1,
    year: now.getFullYear(),
    totalWorkingDays: 22,
    presentDays: 20,
  })
  const [calculating, setCalculating] = useState(false)
  const [latestPayroll, setLatestPayroll] = useState(null)
  const [calcError, setCalcError] = useState('')

  const [historyEmpIdDraft, setHistoryEmpIdDraft] = useState(null)
  const [loadingHistory, setLoadingHistory] = useState(false)
  const [historyList, setHistoryList] = useState([])
  const [historyEmployee, setHistoryEmployee] = useState(null)
  const [selectedPayslip, setSelectedPayslip] = useState(null)

  const structEmpId = structForm.employeeId ?? activeEmpId ?? ''
  const lookupStructId = lookupStructIdDraft ?? activeEmpId ?? ''
  const calcEmpId = calcForm.employeeId ?? activeEmpId ?? ''
  const historyEmpId = historyEmpIdDraft ?? activeEmpId ?? ''

  const previewGross =
    Number(structForm.basicSalary || 0) +
    Number(structForm.hra || 0) +
    Number(structForm.otherAllowance || 0)
  const previewDeductions = Number(structForm.pf || 0) + Number(structForm.esi || 0)

  async function handleAddStructure(e) {
    e.preventDefault()
    if (!structEmpId || !structForm.basicSalary) {
      notify('error', 'Missing details', 'Employee ID and Basic Salary are required.')
      return
    }
    setSavingStruct(true)
    try {
      const saved = await addSalaryStructure({ ...structForm, employeeId: structEmpId })
      setLoadedStructure(saved)
      setLookupStructIdDraft(String(saved.employeeId))
      setCalcForm((p) => ({ ...p, employeeId: String(saved.employeeId) }))
      setHistoryEmpIdDraft(String(saved.employeeId))
      onSelectEmpId(String(saved.employeeId))
      notify('success', 'Salary Saved', `Salary structure saved for Employee #${saved.employeeId}`)
    } catch (err) {
      notify('error', 'Could not save salary structure', err.message)
    } finally {
      setSavingStruct(false)
    }
  }

  async function handleLookupStructure(e) {
    e?.preventDefault()
    const id = String(lookupStructId || '').trim()
    if (!id) {
      notify('error', 'Employee ID required', 'Enter an Employee ID to look up salary structure.')
      return
    }
    setLoadingStruct(true)
    setStructError('')
    try {
      const data = await getSalaryStructure(id)
      setLoadedStructure(data)
      onSelectEmpId(String(data.employeeId))
    } catch (err) {
      setLoadedStructure(null)
      setStructError(err.message || 'Salary structure not found.')
    } finally {
      setLoadingStruct(false)
    }
  }

  async function loadHistory(empIdToFetch = historyEmpId) {
    const id = String(empIdToFetch || '').trim()
    if (!id) return
    setLoadingHistory(true)
    try {
      const [rows, empInfo] = await Promise.all([
        getPayrollHistory(id),
        getEmployeeById(id).catch(() => null),
      ])
      setHistoryList(Array.isArray(rows) ? rows : [])
      setHistoryEmployee(
        empInfo || recentEmployees.find((r) => String(r.empId) === id) || null
      )
      onSelectEmpId(id)
    } catch (err) {
      notify('error', 'Failed to load payroll history', err.message)
    } finally {
      setLoadingHistory(false)
    }
  }

  async function handleCalculatePayroll(e) {
    e.preventDefault()
    const empId = String(calcEmpId || '').trim()
    if (!empId) {
      notify('error', 'Employee ID required', 'Enter an Employee ID to calculate salary.')
      return
    }
    setCalculating(true)
    setCalcError('')
    try {
      let result
      if (calcMode === 'auto') {
        result = await calculateSalaryFromAttendance({
          empId,
          month: calcForm.month,
          year: calcForm.year,
          totalWorkingDays: calcForm.totalWorkingDays,
        })
      } else {
        result = await calculateSalaryManual({ ...calcForm, employeeId: empId })
      }
      setLatestPayroll(result)
      setHistoryEmpIdDraft(empId)
      onSelectEmpId(empId)
      notify(
        'success',
        'Payroll Processed',
        `Net salary for #${empId} (${getMonthName(result.month)} ${result.year}): ${formatCurrency(result.netSalary)}`
      )
      await loadHistory(empId)
    } catch (err) {
      setCalcError(err.message || 'Unable to process payroll.')
      notify('error', 'Payroll failed', err.message)
    } finally {
      setCalculating(false)
    }
  }

  return (
    <>
      <div className="grid-2">
        <div className="card">
          <div className="card-header">
            <div>
              <h2 className="card-title">Salary Structure</h2>
              <p className="card-subtitle">View or set up an employee&apos;s compensation</p>
            </div>
          </div>

          <form onSubmit={handleLookupStructure} className="input-row" style={{ marginBottom: 16 }}>
            <input
              type="number"
              className="input"
              placeholder="Find salary structure by Employee ID"
              value={lookupStructId}
              onChange={(e) => setLookupStructIdDraft(e.target.value)}
            />
            <button type="submit" className="btn btn-secondary" disabled={loadingStruct}>
              <IconSearch />
              {loadingStruct ? 'Loading…' : 'View'}
            </button>
          </form>

          {structError && (
            <div className="banner banner-warning" style={{ marginBottom: 14 }}>
              {structError}
            </div>
          )}

          {loadedStructure && (
            <div className="kv-grid" style={{ marginBottom: 18 }}>
              <div className="kv-item">
                <div className="kv-key">Employee ID</div>
                <div className="kv-val">#{loadedStructure.employeeId}</div>
              </div>
              <div className="kv-item">
                <div className="kv-key">Basic Salary</div>
                <div className="kv-val">{formatCurrency(loadedStructure.basicSalary)}</div>
              </div>
              <div className="kv-item">
                <div className="kv-key">HRA</div>
                <div className="kv-val">{formatCurrency(loadedStructure.hra)}</div>
              </div>
              <div className="kv-item">
                <div className="kv-key">Other Allowance</div>
                <div className="kv-val">{formatCurrency(loadedStructure.otherAllowance)}</div>
              </div>
              <div className="kv-item">
                <div className="kv-key">PF</div>
                <div className="kv-val">{formatCurrency(loadedStructure.pf)}</div>
              </div>
              <div className="kv-item">
                <div className="kv-key">ESI</div>
                <div className="kv-val">{formatCurrency(loadedStructure.esi)}</div>
              </div>
            </div>
          )}

          <div style={{ borderTop: '1px solid var(--border)', paddingTop: 16 }}>
            <div className="form-label" style={{ marginBottom: 12 }}>
              New Salary Structure
            </div>
            <form onSubmit={handleAddStructure} className="form-grid">
              <div className="form-field">
                <label className="form-label" htmlFor="st-emp-id">
                  Employee ID *
                </label>
                <input
                  id="st-emp-id"
                  type="number"
                  className="input"
                  placeholder="e.g. 101"
                  value={structEmpId}
                  onChange={(e) => setStructForm({ ...structForm, employeeId: e.target.value })}
                  required
                />
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="st-basic">
                  Basic Salary *
                </label>
                <input
                  id="st-basic"
                  type="number"
                  step="0.01"
                  className="input"
                  value={structForm.basicSalary}
                  onChange={(e) => setStructForm({ ...structForm, basicSalary: e.target.value })}
                  required
                />
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="st-hra">
                  HRA
                </label>
                <input
                  id="st-hra"
                  type="number"
                  step="0.01"
                  className="input"
                  value={structForm.hra}
                  onChange={(e) => setStructForm({ ...structForm, hra: e.target.value })}
                />
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="st-allow">
                  Other Allowance
                </label>
                <input
                  id="st-allow"
                  type="number"
                  step="0.01"
                  className="input"
                  value={structForm.otherAllowance}
                  onChange={(e) => setStructForm({ ...structForm, otherAllowance: e.target.value })}
                />
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="st-pf">
                  PF
                </label>
                <input
                  id="st-pf"
                  type="number"
                  step="0.01"
                  className="input"
                  value={structForm.pf}
                  onChange={(e) => setStructForm({ ...structForm, pf: e.target.value })}
                />
              </div>

              <div className="form-field">
                <label className="form-label" htmlFor="st-esi">
                  ESI
                </label>
                <input
                  id="st-esi"
                  type="number"
                  step="0.01"
                  className="input"
                  value={structForm.esi}
                  onChange={(e) => setStructForm({ ...structForm, esi: e.target.value })}
                />
              </div>

              <div className="form-field full">
                <div className="banner banner-info" style={{ justifyContent: 'space-between' }}>
                  <span>
                    Gross: <strong>{formatCurrency(previewGross)}</strong>
                  </span>
                  <span>
                    Deductions: <strong>{formatCurrency(previewDeductions)}</strong>
                  </span>
                </div>
              </div>

              <div className="form-field full">
                <button type="submit" className="btn btn-primary" disabled={savingStruct}>
                  <IconWallet />
                  {savingStruct ? 'Saving…' : 'Save Salary Structure'}
                </button>
              </div>
            </form>
          </div>
        </div>

        <div className="card" style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
          <div className="card-header" style={{ marginBottom: 0 }}>
            <div>
              <h2 className="card-title">Run Monthly Payroll</h2>
              <p className="card-subtitle">Calculate monthly salary and generate a payslip</p>
            </div>
          </div>

          <div className="sub-tabs" role="tablist">
            <button
              type="button"
              className={`sub-tab ${calcMode === 'auto' ? 'active' : ''}`}
              onClick={() => setCalcMode('auto')}
            >
              Use Attendance Records
            </button>
            <button
              type="button"
              className={`sub-tab ${calcMode === 'manual' ? 'active' : ''}`}
              onClick={() => setCalcMode('manual')}
            >
              Enter Present Days
            </button>
          </div>

          <form onSubmit={handleCalculatePayroll} className="form-grid">
            <div className="form-field">
              <label className="form-label" htmlFor="pay-emp-id">
                Employee ID *
              </label>
              <input
                id="pay-emp-id"
                type="number"
                className="input"
                placeholder="e.g. 101"
                value={calcEmpId}
                onChange={(e) => setCalcForm({ ...calcForm, employeeId: e.target.value })}
                required
              />
            </div>

            <div className="form-field">
              <label className="form-label" htmlFor="pay-month">
                Month
              </label>
              <select
                id="pay-month"
                className="input"
                value={calcForm.month}
                onChange={(e) => setCalcForm({ ...calcForm, month: Number(e.target.value) })}
              >
                {MONTHS.map((m) => (
                  <option key={m.value} value={m.value}>
                    {m.label}
                  </option>
                ))}
              </select>
            </div>

            <div className="form-field">
              <label className="form-label" htmlFor="pay-year">
                Year
              </label>
              <input
                id="pay-year"
                type="number"
                min="2000"
                className="input"
                value={calcForm.year}
                onChange={(e) => setCalcForm({ ...calcForm, year: Number(e.target.value) })}
                required
              />
            </div>

            <div className="form-field">
              <label className="form-label" htmlFor="pay-work-days">
                Working Days *
              </label>
              <input
                id="pay-work-days"
                type="number"
                min="1"
                max="31"
                className="input"
                value={calcForm.totalWorkingDays}
                onChange={(e) => setCalcForm({ ...calcForm, totalWorkingDays: Number(e.target.value) })}
                required
              />
            </div>

            {calcMode === 'manual' && (
              <div className="form-field full">
                <label className="form-label" htmlFor="pay-present-days">
                  Present Days *
                </label>
                <input
                  id="pay-present-days"
                  type="number"
                  min="0"
                  max={calcForm.totalWorkingDays}
                  className="input"
                  value={calcForm.presentDays}
                  onChange={(e) => setCalcForm({ ...calcForm, presentDays: Number(e.target.value) })}
                  required
                />
              </div>
            )}

            {calcError && (
              <div className="form-field full banner banner-error">
                {calcError}
              </div>
            )}

            <div className="form-field full">
              <button type="submit" className="btn btn-primary" disabled={calculating}>
                <IconWallet />
                {calculating ? 'Calculating…' : 'Calculate Salary'}
              </button>
            </div>
          </form>

          {latestPayroll && (
            <div style={{ borderTop: '1px solid var(--border)', paddingTop: 16 }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
                <span style={{ fontWeight: 700 }}>
                  {getMonthName(latestPayroll.month)} {latestPayroll.year} Summary
                </span>
                <button
                  type="button"
                  className="btn btn-soft btn-sm"
                  onClick={() => setSelectedPayslip(latestPayroll)}
                >
                  <IconPrinter />
                  View Payslip
                </button>
              </div>
              <div className="kv-grid">
                <div className="kv-item">
                  <div className="kv-key">Gross Salary</div>
                  <div className="kv-val">{formatCurrency(latestPayroll.grossSalary)}</div>
                </div>
                <div className="kv-item">
                  <div className="kv-key">Net Salary</div>
                  <div className="kv-val" style={{ color: 'var(--emerald)' }}>
                    {formatCurrency(latestPayroll.netSalary)}
                  </div>
                </div>
                <div className="kv-item">
                  <div className="kv-key">Present Days</div>
                  <div className="kv-val">
                    {latestPayroll.presentDays} / {latestPayroll.totalWorkingDays}
                  </div>
                </div>
                <div className="kv-item">
                  <div className="kv-key">Total Deductions</div>
                  <div className="kv-val">
                    {formatCurrency(
                      Number(latestPayroll.absentDeduction || 0) +
                        Number(latestPayroll.pf || 0) +
                        Number(latestPayroll.esi || 0)
                    )}
                  </div>
                </div>
              </div>
            </div>
          )}
        </div>
      </div>

      <div className="card">
        <div className="card-header">
          <div>
            <h2 className="card-title">Payroll History</h2>
            <p className="card-subtitle">Past salary calculations and printable payslips</p>
          </div>
          <form
            onSubmit={(e) => {
              e.preventDefault()
              loadHistory()
            }}
            className="input-row"
          >
            <input
              type="number"
              className="input"
              style={{ width: 170 }}
              placeholder="Employee ID"
              value={historyEmpId}
              onChange={(e) => setHistoryEmpIdDraft(e.target.value)}
            />
            <button type="submit" className="btn btn-secondary" disabled={loadingHistory}>
              <IconSearch />
              {loadingHistory ? 'Loading…' : 'Load History'}
            </button>
          </form>
        </div>

        {historyList.length === 0 ? (
          <div className="empty-state">
            Enter an Employee ID and click <strong>Load History</strong> to view payslips.
          </div>
        ) : (
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th>Period</th>
                  <th>Present / Working</th>
                  <th>Absent</th>
                  <th>Gross Salary</th>
                  <th>Absent Deduction</th>
                  <th>PF + ESI</th>
                  <th>Net Salary</th>
                  <th>Processed On</th>
                  <th>Payslip</th>
                </tr>
              </thead>
              <tbody>
                {historyList.map((row) => (
                  <tr key={row.id || `${row.employeeId}-${row.month}-${row.year}`}>
                    <td style={{ fontWeight: 600 }}>
                      {getMonthName(row.month)} {row.year}
                    </td>
                    <td>
                      {row.presentDays} / {row.totalWorkingDays}
                    </td>
                    <td>
                      <span className={`badge ${row.absentDays > 0 ? 'badge-warning' : 'badge-success'}`}>
                        {row.absentDays} days
                      </span>
                    </td>
                    <td>{formatCurrency(row.grossSalary)}</td>
                    <td>{formatCurrency(row.absentDeduction)}</td>
                    <td>{formatCurrency(Number(row.pf || 0) + Number(row.esi || 0))}</td>
                    <td style={{ fontWeight: 700, color: 'var(--emerald)' }}>
                      {formatCurrency(row.netSalary)}
                    </td>
                    <td style={{ color: 'var(--text-muted)', fontSize: 12 }}>
                      {formatDateTime(row.calculatedAt)}
                    </td>
                    <td>
                      <button
                        type="button"
                        className="btn btn-soft btn-sm"
                        onClick={() => setSelectedPayslip(row)}
                      >
                        <IconPrinter />
                        View
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <PayslipModal
        payroll={selectedPayslip}
        employee={historyEmployee}
        onClose={() => setSelectedPayslip(null)}
      />
    </>
  )
}
