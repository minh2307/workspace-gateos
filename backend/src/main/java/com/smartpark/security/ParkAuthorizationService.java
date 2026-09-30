package com.smartpark.security;

import com.smartpark.common.exception.ResourceNotFoundException;
import com.smartpark.domain.employee.entity.Employee;
import com.smartpark.domain.employee.repository.EmployeeParkAssignmentRepository;
import com.smartpark.domain.employee.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ParkAuthorizationService {
    private final CurrentUserService currentUserService;
    private final EmployeeRepository employeeRepository;
    private final EmployeeParkAssignmentRepository assignmentRepository;

    @Transactional(readOnly = true)
    public boolean canEmployeeAccessPark(Long employeeId, Long parkId) {
        return employeeRepository.findById(employeeId)
                .filter(employee -> employee.getStatus() == Employee.EmployeeStatus.ACTIVE)
                .isPresent()
                && assignmentRepository.hasActiveAssignment(employeeId, parkId, LocalDateTime.now());
    }

    @Transactional(readOnly = true)
    public boolean canCurrentEmployeeAccessPark(Long parkId) {
        if (currentUserService.isAdmin()) return true;
        if (!currentUserService.isEmployee()) return false;
        return canEmployeeAccessPark(currentEmployeeId(), parkId);
    }

    @Transactional(readOnly = true)
    public void requireCurrentEmployeeAccessToPark(Long parkId) {
        if (!canCurrentEmployeeAccessPark(parkId)) {
            throw new AccessDeniedException("Employee is not assigned to this park");
        }
    }

    @Transactional(readOnly = true)
    public List<Long> currentEmployeeParkIds() {
        if (!currentUserService.isEmployee()) throw new AccessDeniedException("Employee role required");
        return assignmentRepository.findActiveParkIds(currentEmployeeId(), LocalDateTime.now());
    }

    @Transactional(readOnly = true)
    public Long currentEmployeeId() {
        return employeeRepository.findByUserId(currentUserService.currentUserId())
                .filter(employee -> employee.getStatus() == Employee.EmployeeStatus.ACTIVE)
                .map(Employee::getId)
                .orElseThrow(() -> new ResourceNotFoundException("Active employee", currentUserService.currentUserId()));
    }
}
