package com.abes.hcldatabase.service;


import com.abes.hcldatabase.dto.MonthlyAttendanceResponse;
import com.abes.hcldatabase.model.Attendance;
import com.abes.hcldatabase.model.Employee;
import com.abes.hcldatabase.repository.AttendanceRepo;
import com.abes.hcldatabase.repository.EmployeeRepo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.YearMonth;

@Service
public class AttendanceService {
    @Autowired
    private AttendanceRepo attendanceRepository;

    @Autowired
    private EmployeeRepo employeeRepository;


    public String markAttendance(Attendance attendance){
        long emp_id=attendance.getEmployee().getEmpId();
        if(employeeRepository.existsById(emp_id)){
//           if(attendanceRepository.existsByEmployeeEmpIdAndAttendanceDate(emp_id, LocalDate.now()))

            attendanceRepository.save(attendance);
        }
        return  "Attendance marked successfully!!!";
    }


    public MonthlyAttendanceResponse getMonthlyAttendance(
            long empId, int month, int year) {
        System.out.println("Attedance:"+empId+""+month+""+year);
        if (month < 1 || month > 12) {
            throw new IllegalArgumentException("Invalid month");
        }

        YearMonth yearMonth = YearMonth.of(year, month);

        LocalDate startDate = yearMonth.atDay(1);
        LocalDate endDate = yearMonth.atEndOfMonth();
        System.out.println("startDate"+startDate);
        System.out.println("endDate"+endDate);

        Employee employee = employeeRepository.findById(empId)
                .orElseThrow(() ->
                        new RuntimeException("Employee not found"));

        long presentDays =
                attendanceRepository.countPresentDays(
                        empId, startDate, endDate
                );
        System.out.println("Preseent Days"+presentDays);
        System.out.println("hey,emp details:"+employee.getEmpId()+
                employee.getEmpName()+
                employee.getDesignation());
        return new MonthlyAttendanceResponse(
                employee.getEmpId(),
                employee.getEmpName(),
                employee.getDesignation(),
                month,
                year,
                Math.toIntExact(presentDays)
        );
    }


}
