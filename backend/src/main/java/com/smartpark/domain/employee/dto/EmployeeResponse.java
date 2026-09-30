package com.smartpark.domain.employee.dto;

import com.smartpark.domain.employee.entity.Employee;
import java.time.LocalDate;

public record EmployeeResponse(Long id, String employeeCode, String fullName, String phone, String email,
                               LocalDate hireDate, Employee.EmployeeStatus status) {
    public static EmployeeResponse from(Employee e) { return new EmployeeResponse(e.getId(), "EMP-" + e.getId(), e.getFullName(),
            e.getPhone(), e.getEmail(), e.getHireDate(), e.getStatus()); }
}
