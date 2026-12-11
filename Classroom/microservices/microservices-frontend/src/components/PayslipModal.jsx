import { IconPrinter } from './Icons'
import { formatCurrency, formatDateTime, getMonthName } from '../utils/formatters'

export function PayslipModal({ payroll, employee, onClose }) {
  if (!payroll) return null

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-card payslip-print-root" onClick={(e) => e.stopPropagation()}>
        <div className="payslip-sheet">
          <div className="payslip-header">
            <div>
              <div style={{ fontSize: 11, textTransform: 'uppercase', letterSpacing: '0.08em', color: 'var(--primary)', fontWeight: 700 }}>
                Salary Payslip
              </div>
              <h2 style={{ fontSize: 20, marginTop: 2 }}>
                {getMonthName(payroll.month)} {payroll.year}
              </h2>
              <div style={{ fontSize: 12.5, color: 'var(--text-muted)', marginTop: 2 }}>
                Payslip #{payroll.id} · Generated {formatDateTime(payroll.calculatedAt)}
              </div>
            </div>
            <span className="badge badge-success">Paid</span>
          </div>

          <div className="kv-grid" style={{ marginBottom: 16 }}>
            <div className="kv-item">
              <div className="kv-key">Employee ID</div>
              <div className="kv-val">#{payroll.employeeId}</div>
            </div>
            <div className="kv-item">
              <div className="kv-key">Employee Name</div>
              <div className="kv-val">{employee?.empName || '—'}</div>
            </div>
            <div className="kv-item">
              <div className="kv-key">Designation</div>
              <div className="kv-val">{employee?.designation || '—'}</div>
            </div>
            <div className="kv-item">
              <div className="kv-key">Attendance</div>
              <div className="kv-val">
                {payroll.presentDays} / {payroll.totalWorkingDays} present ({payroll.absentDays} absent)
              </div>
            </div>
          </div>

          <div className="payslip-rows">
            <div className="payslip-box">
              <h4>Earnings</h4>
              <div className="payslip-line">
                <span>Gross Monthly Salary</span>
                <strong>{formatCurrency(payroll.grossSalary)}</strong>
              </div>
            </div>

            <div className="payslip-box">
              <h4>Deductions</h4>
              <div className="payslip-line">
                <span>Absent Deduction ({payroll.absentDays}d)</span>
                <span>{formatCurrency(payroll.absentDeduction)}</span>
              </div>
              <div className="payslip-line">
                <span>Provident Fund (PF)</span>
                <span>{formatCurrency(payroll.pf)}</span>
              </div>
              <div className="payslip-line">
                <span>ESI</span>
                <span>{formatCurrency(payroll.esi)}</span>
              </div>
            </div>
          </div>

          <div className="payslip-total">
            <div>
              <div style={{ fontSize: 12, color: 'var(--primary-text)', fontWeight: 600 }}>Net Payable Salary</div>
              <div style={{ fontSize: 11.5, color: 'var(--text-secondary)' }}>
                Gross minus deductions
              </div>
            </div>
            <div style={{ fontSize: 22, fontWeight: 800, color: 'var(--primary-text)' }}>
              {formatCurrency(payroll.netSalary)}
            </div>
          </div>

          <div className="no-print" style={{ display: 'flex', justifyContent: 'flex-end', gap: 10, marginTop: 20 }}>
            <button type="button" className="btn btn-secondary" onClick={onClose}>
              Close
            </button>
            <button type="button" className="btn btn-primary" onClick={() => window.print()}>
              <IconPrinter />
              Print Payslip
            </button>
          </div>
        </div>
      </div>
    </div>
  )
}
