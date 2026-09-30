package com.smartpark.domain.customer.dto;

import com.smartpark.domain.customer.entity.Customer;

import java.time.LocalDate;

public record CustomerProfileResponse(
        String fullName,
        String phone,
        LocalDate birthDate,
        Customer.Gender gender,
        String address
) {
    public static CustomerProfileResponse from(Customer customer) {
        return new CustomerProfileResponse(customer.getFullName(), customer.getPhone(), customer.getBirthDate(),
                customer.getGender(), customer.getAddress());
    }
}
