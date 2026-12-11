const ATTENDANCE_BASE = '/v1/user/api'
const PAYROLL_BASE = '/api/payroll'

async function request(url, options = {}) {
  const response = await fetch(url, options)
  const rawText = await response.text()

  let parsed = null
  if (rawText && rawText.trim().length > 0) {
    try {
      parsed = JSON.parse(rawText)
    } catch {
      parsed = rawText
    }
  }

  if (!response.ok) {
    const serverMsg =
      (parsed && typeof parsed === 'object' && (parsed.message || parsed.error)) ||
      (typeof parsed === 'string' && parsed) ||
      `Request failed (${response.status})`
    const error = new Error(serverMsg)
    error.status = response.status
    throw error
  }

  return parsed
}

export async function addEmployee(employee) {
  return request(`${ATTENDANCE_BASE}/addemp`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      empId: Number(employee.empId),
      empName: employee.empName.trim(),
      designation: employee.designation.trim(),
      stack: employee.stack.trim(),
      email: employee.email.trim(),
      password: employee.password,
    }),
  })
}

export async function getEmployeeById(empId) {
  return request(`${ATTENDANCE_BASE}/findbyid/${encodeURIComponent(empId)}`)
}

function normalizeLocalDateTime(value) {
  if (!value) return null
  return value.length === 16 ? `${value}:00` : value
}

export async function markAttendance(payload) {
  return request(`${ATTENDANCE_BASE}/attendance/markattendance`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      employee: { empId: Number(payload.empId) },
      attendancedate: payload.attendancedate,
      inTime: normalizeLocalDateTime(payload.inTime),
      outTime: normalizeLocalDateTime(payload.outTime),
      comment: payload.comment?.trim() || '',
    }),
  })
}

export async function getMonthlyAttendance(empId, month, year) {
  const params = new URLSearchParams({
    month: String(month),
    year: String(year),
  })
  return request(`${ATTENDANCE_BASE}/attendance/employee/${encodeURIComponent(empId)}/monthly?${params}`)
}

export async function addSalaryStructure(structure) {
  return request(`${PAYROLL_BASE}/structure`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      employeeId: Number(structure.employeeId),
      basicSalary: Number(structure.basicSalary || 0),
      hra: Number(structure.hra || 0),
      otherAllowance: Number(structure.otherAllowance || 0),
      pf: Number(structure.pf || 0),
      esi: Number(structure.esi || 0),
    }),
  })
}

export async function getSalaryStructure(employeeId) {
  return request(`${PAYROLL_BASE}/structure/${encodeURIComponent(employeeId)}`)
}

export async function calculateSalaryManual({
  employeeId,
  month,
  year,
  totalWorkingDays,
  presentDays,
}) {
  const params = new URLSearchParams({
    employeeId: String(employeeId),
    month: String(month),
    year: String(year),
    totalWorkingDays: String(totalWorkingDays),
    presentDays: String(presentDays),
  })
  return request(`${PAYROLL_BASE}/calculate?${params}`, { method: 'POST' })
}

export async function calculateSalaryFromAttendance({
  empId,
  month,
  year,
  totalWorkingDays,
}) {
  const params = new URLSearchParams({
    empId: String(empId),
    month: String(month),
    year: String(year),
    totalWorkingDays: String(totalWorkingDays),
  })
  return request(`${PAYROLL_BASE}/calculate-from-attendance?${params}`, { method: 'POST' })
}

export async function getPayrollHistory(employeeId) {
  return request(`${PAYROLL_BASE}/history/${encodeURIComponent(employeeId)}`)
}
