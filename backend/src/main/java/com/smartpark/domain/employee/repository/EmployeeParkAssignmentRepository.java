package com.smartpark.domain.employee.repository;

import com.smartpark.domain.employee.entity.EmployeeParkAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;

public interface EmployeeParkAssignmentRepository extends JpaRepository<EmployeeParkAssignment, Long> {
    @Query("""
            select (count(a) > 0) from EmployeeParkAssignment a
            where a.employee.id = :employeeId and a.park.id = :parkId
              and a.status = com.smartpark.domain.employee.entity.EmployeeParkAssignment.AssignmentStatus.ACTIVE
              and a.assignedFrom <= :now
              and (a.assignedUntil is null or a.assignedUntil >= :now)
            """)
    boolean hasActiveAssignment(Long employeeId, Long parkId, LocalDateTime now);

    @Query("""
            select distinct a.park.id from EmployeeParkAssignment a
            where a.employee.id = :employeeId
              and a.status = com.smartpark.domain.employee.entity.EmployeeParkAssignment.AssignmentStatus.ACTIVE
              and a.assignedFrom <= :now
              and (a.assignedUntil is null or a.assignedUntil >= :now)
            """)
    List<Long> findActiveParkIds(Long employeeId, LocalDateTime now);
}
