package com.smartpark.domain.customer.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.customer.entity.Customer;
import com.smartpark.domain.customer.service.CustomerService;
import com.smartpark.domain.customer.dto.CustomerProfileResponse;
import com.smartpark.domain.customer.dto.AdminCustomerResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/customers")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerService customerService;

    @GetMapping("/me")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<CustomerProfileResponse>> me() {
        return ResponseEntity.ok(ApiResponse.success(CustomerProfileResponse.from(customerService.findCurrent())));
    }

    @PutMapping("/me")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<CustomerProfileResponse>> updateMe(@RequestBody Customer customer) {
        return ResponseEntity.ok(ApiResponse.success(CustomerProfileResponse.from(customerService.updateCurrent(customer))));
    }

    @GetMapping
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Page<AdminCustomerResponse>>> findAll(Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(customerService.findAll(pageable).map(AdminCustomerResponse::from)));
    }

    @GetMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<AdminCustomerResponse>> findById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(AdminCustomerResponse.from(customerService.findById(id))));
    }

    @PostMapping
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<AdminCustomerResponse>> create(@RequestBody Customer customer) {
        return ResponseEntity.ok(ApiResponse.success(AdminCustomerResponse.from(customerService.create(customer))));
    }

    @PutMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<AdminCustomerResponse>> update(@PathVariable Long id, @RequestBody Customer customer) {
        return ResponseEntity.ok(ApiResponse.success(AdminCustomerResponse.from(customerService.update(id, customer))));
    }

    @DeleteMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<String>> delete(@PathVariable Long id) {
        customerService.softDelete(id);
        return ResponseEntity.ok(ApiResponse.success("Khách hàng đã bị vô hiệu hóa thành công."));
    }
}
