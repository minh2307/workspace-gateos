package com.smartpark.domain.employee.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.employee.entity.Employee;
import com.smartpark.domain.employee.service.EmployeeService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/employees")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<Employee>>> findAll(Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(employeeService.findAll(pageable)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Employee>> findById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(employeeService.findById(id)));
    }

    @PostMapping("/departments/{departmentId}")
    public ResponseEntity<ApiResponse<Employee>> create(@PathVariable Long departmentId, @RequestBody Employee employee) {
        return ResponseEntity.ok(ApiResponse.success(employeeService.create(departmentId, employee)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<String>> delete(@PathVariable Long id) {
        employeeService.softDelete(id);
        return ResponseEntity.ok(ApiResponse.success("Nhân viên đã bị vô hiệu hóa thành công."));
    }
}
