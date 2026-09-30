package com.smartpark.domain.customer.dto;

import com.smartpark.domain.customer.entity.Customer;
import java.time.LocalDate;

public record AdminCustomerResponse(String customerCode, String fullName, String phone, LocalDate birthDate,
                                    Customer.Gender gender, String address, Customer.CustomerStatus status) {
    public static AdminCustomerResponse from(Customer c) { return new AdminCustomerResponse("CUS-" + c.getId(),
            c.getFullName(), c.getPhone(), c.getBirthDate(), c.getGender(), c.getAddress(), c.getStatus()); }
}
