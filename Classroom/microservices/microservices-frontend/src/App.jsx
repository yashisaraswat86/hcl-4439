import { useCallback, useState } from 'react'
import { IconCalendar, IconUsers, IconWallet } from './components/Icons'
import { ToastContainer } from './components/Toast'
import { AttendanceView } from './views/AttendanceView'
import { EmployeesView } from './views/EmployeesView'
import { PayrollView } from './views/PayrollView'

const NAV_ITEMS = [
  { id: 'employees', label: 'Employees', icon: IconUsers },
  { id: 'attendance', label: 'Attendance', icon: IconCalendar },
  { id: 'payroll', label: 'Payroll', icon: IconWallet },
]

const PAGE_META = {
  employees: {
    title: 'Employees',
    subtitle: 'Add new employees and search profiles',
  },
  attendance: {
    title: 'Attendance',
    subtitle: 'Mark daily attendance and view monthly summaries',
  },
  payroll: {
    title: 'Payroll & Payslips',
    subtitle: 'Manage salary structures, calculate monthly pay, and print payslips',
  },
}

const RECENT_STORAGE_KEY = 'hrms_recent_employees_v1'

export function App() {
  const [activeTab, setActiveTab] = useState('employees')
  const [activeEmpId, setActiveEmpId] = useState('')
  const [recentEmployees, setRecentEmployees] = useState(() => {
    try {
      const saved = localStorage.getItem(RECENT_STORAGE_KEY)
      return saved ? JSON.parse(saved) : []
    } catch {
      return []
    }
  })

  const [toasts, setToasts] = useState([])

  const notify = useCallback((type, title, message = '') => {
    const id = `${Date.now()}-${Math.random().toString(36).slice(2, 7)}`
    setToasts((prev) => [...prev, { id, type, title, message }])
    setTimeout(() => {
      setToasts((prev) => prev.filter((t) => t.id !== id))
    }, 4500)
  }, [])

  const dismissToast = useCallback((id) => {
    setToasts((prev) => prev.filter((t) => t.id !== id))
  }, [])

  const rememberEmployee = useCallback((emp) => {
    if (!emp?.empId) return
    setRecentEmployees((prev) => {
      const filtered = prev.filter((item) => String(item.empId) !== String(emp.empId))
      const updated = [
        {
          empId: emp.empId,
          empName: emp.empName || '',
          designation: emp.designation || '',
        },
        ...filtered,
      ].slice(0, 8)
      try {
        localStorage.setItem(RECENT_STORAGE_KEY, JSON.stringify(updated))
      } catch {
        // ignore storage quota errors
      }
      return updated
    })
  }, [])

  const meta = PAGE_META[activeTab]

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-mark">
            <IconUsers />
          </div>
          <div>
            <div className="brand-title">HRMS Portal</div>
            <div className="brand-sub">People &amp; Payroll</div>
          </div>
        </div>

        <div className="nav-section-label">Menu</div>
        <nav className="nav-list" aria-label="Main navigation">
          {NAV_ITEMS.map((item) => {
            const Icon = item.icon
            return (
              <button
                key={item.id}
                type="button"
                className={`nav-item ${activeTab === item.id ? 'active' : ''}`}
                onClick={() => setActiveTab(item.id)}
              >
                <Icon />
                <span>{item.label}</span>
              </button>
            )
          })}
        </nav>
      </aside>

      <div className="main-area">
        <header className="topbar">
          <div className="topbar-title-group">
            <h1>{meta.title}</h1>
            <p>{meta.subtitle}</p>
          </div>

          <div className="topbar-controls">
            <div className="active-emp-pill">
              <label htmlFor="global-emp-id">Employee ID</label>
              <input
                id="global-emp-id"
                type="number"
                placeholder="e.g. 101"
                value={activeEmpId}
                onChange={(e) => setActiveEmpId(e.target.value)}
              />
            </div>
          </div>
        </header>

        <main className="page-content">
          {activeTab === 'employees' && (
            <EmployeesView
              activeEmpId={activeEmpId}
              onSelectEmpId={setActiveEmpId}
              recentEmployees={recentEmployees}
              onRememberEmployee={rememberEmployee}
              onNavigate={setActiveTab}
              notify={notify}
            />
          )}

          {activeTab === 'attendance' && (
            <AttendanceView
              activeEmpId={activeEmpId}
              onSelectEmpId={setActiveEmpId}
              onRememberEmployee={rememberEmployee}
              notify={notify}
            />
          )}

          {activeTab === 'payroll' && (
            <PayrollView
              activeEmpId={activeEmpId}
              onSelectEmpId={setActiveEmpId}
              recentEmployees={recentEmployees}
              notify={notify}
            />
          )}
        </main>
      </div>

      <ToastContainer toasts={toasts} onDismiss={dismissToast} />
    </div>
  )
}

export default App
