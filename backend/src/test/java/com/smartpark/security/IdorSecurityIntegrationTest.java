package com.smartpark.security;

import com.smartpark.common.exception.ResourceNotFoundException;
import com.smartpark.domain.auth.entity.User;
import com.smartpark.domain.auth.repository.UserRepository;
import com.smartpark.domain.customer.entity.Customer;
import com.smartpark.domain.customer.repository.CustomerRepository;
import com.smartpark.domain.order.entity.Order;
import com.smartpark.domain.order.repository.OrderRepository;
import com.smartpark.domain.order.service.OrderService;
import com.smartpark.domain.employee.entity.Employee;
import com.smartpark.domain.employee.entity.EmployeeParkAssignment;
import com.smartpark.domain.employee.repository.EmployeeRepository;
import com.smartpark.domain.employee.repository.EmployeeParkAssignmentRepository;
import com.smartpark.domain.park.entity.Park;
import com.smartpark.domain.park.repository.ParkRepository;
import com.smartpark.domain.ticket.entity.Ticket;
import com.smartpark.domain.ticket.entity.TicketType;
import com.smartpark.domain.ticket.repository.TicketRepository;
import com.smartpark.domain.ticket.repository.TicketTypeRepository;
import com.smartpark.domain.ticket.service.TicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class IdorSecurityIntegrationTest {

    @Autowired private UserRepository userRepository;
    @Autowired private CustomerRepository customerRepository;
    @Autowired private ParkRepository parkRepository;
    @Autowired private TicketTypeRepository ticketTypeRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private TicketRepository ticketRepository;
    @Autowired private OrderService orderService;
    @Autowired private TicketService ticketService;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private EmployeeParkAssignmentRepository assignmentRepository;

    private Order orderA;
    private Order orderB;
    private Ticket ticketA;
    private Ticket ticketB;
    private Ticket ticketParkB;

    @BeforeEach
    void setUp() {
        User userA = userRepository.save(User.builder()
                .username("idor-user-a")
                .email("idor-user-a@smartpark.test")
                .passwordHash("hash")
                .status(User.UserStatus.ACTIVE)
                .build());
        User userB = userRepository.save(User.builder()
                .username("idor-user-b")
                .email("idor-user-b@smartpark.test")
                .passwordHash("hash")
                .status(User.UserStatus.ACTIVE)
                .build());
        User staffA = userRepository.save(User.builder()
                .username("idor-staff-a")
                .email("idor-staff-a@smartpark.test")
                .passwordHash("hash")
                .status(User.UserStatus.ACTIVE)
                .build());
        userRepository.save(User.builder()
                .username("idor-admin")
                .email("idor-admin@smartpark.test")
                .passwordHash("hash")
                .status(User.UserStatus.ACTIVE)
                .build());

        Customer customerA = customerRepository.save(Customer.builder()
                .userId(userA.getId())
                .fullName("IDOR User A")
                .phone("0900000101")
                .status(Customer.CustomerStatus.ACTIVE)
                .build());
        Customer customerB = customerRepository.save(Customer.builder()
                .userId(userB.getId())
                .fullName("IDOR User B")
                .phone("0900000102")
                .status(Customer.CustomerStatus.ACTIVE)
                .build());

        Park park = parkRepository.save(Park.builder()
                .name("IDOR Test Park")
                .code("IDOR-PARK")
                .address("Test")
                .maxCapacity(1000)
                .openTime(LocalTime.of(8, 0))
                .closeTime(LocalTime.of(22, 0))
                .status(Park.ParkStatus.ACTIVE)
                .build());
        TicketType ticketType = ticketTypeRepository.save(TicketType.builder()
                .park(park)
                .name("IDOR Adult")
                .standardPrice(BigDecimal.valueOf(100000))
                .totalQuantity(100)
                .availableQuantity(100)
                .type(TicketType.TicketCategory.ADULT)
                .status(TicketType.TicketTypeStatus.ACTIVE)
                .build());
        Park parkB = parkRepository.save(Park.builder()
                .name("IDOR Test Park B").code("IDOR-PARK-B").address("Test B")
                .maxCapacity(1000).openTime(LocalTime.of(8, 0)).closeTime(LocalTime.of(22, 0))
                .status(Park.ParkStatus.ACTIVE).build());
        TicketType ticketTypeB = ticketTypeRepository.save(TicketType.builder()
                .park(parkB).name("IDOR Adult B").standardPrice(BigDecimal.valueOf(100000))
                .totalQuantity(100).availableQuantity(100).type(TicketType.TicketCategory.ADULT)
                .status(TicketType.TicketTypeStatus.ACTIVE).build());
        Employee employeeA = employeeRepository.save(Employee.builder()
                .userId(staffA.getId()).fullName("IDOR Staff A")
                .status(Employee.EmployeeStatus.ACTIVE).build());
        assignmentRepository.save(EmployeeParkAssignment.builder()
                .employee(employeeA).park(park).assignmentRole("GATE_STAFF")
                .status(EmployeeParkAssignment.AssignmentStatus.ACTIVE)
                .assignedFrom(LocalDateTime.now().minusDays(1)).build());

        orderA = orderRepository.save(Order.builder()
                .customer(customerA)
                .orderCode("IDOR-ORDER-A")
                .subtotal(BigDecimal.valueOf(100000))
                .totalAmount(BigDecimal.valueOf(100000))
                .status(Order.OrderStatus.PENDING)
                .build());
        orderB = orderRepository.save(Order.builder()
                .customer(customerB)
                .orderCode("IDOR-ORDER-B")
                .subtotal(BigDecimal.valueOf(100000))
                .totalAmount(BigDecimal.valueOf(100000))
                .status(Order.OrderStatus.PENDING)
                .build());
        ticketA = ticketRepository.save(Ticket.builder()
                .customer(customerA)
                .ticketType(ticketType)
                .ticketCode("IDOR-TICKET-A")
                .validDate(LocalDate.now().plusDays(1))
                .status(Ticket.TicketStatus.PAID)
                .build());
        ticketB = ticketRepository.save(Ticket.builder()
                .customer(customerB)
                .ticketType(ticketType)
                .ticketCode("IDOR-TICKET-B")
                .validDate(LocalDate.now().plusDays(1))
                .status(Ticket.TicketStatus.PAID)
                .build());
        ticketParkB = ticketRepository.save(Ticket.builder()
                .customer(customerB).ticketType(ticketTypeB).ticketCode("IDOR-TICKET-PARK-B")
                .validDate(LocalDate.now()).status(Ticket.TicketStatus.PAID).build());
    }

    @Test
    @WithMockUser(username = "idor-user-a", roles = "CUSTOMER")
    void customerCanReadOwnOrderButNotAnotherCustomerOrder() {
        assertThat(orderService.findByCode(orderA.getOrderCode()).getId()).isEqualTo(orderA.getId());
        assertThatThrownBy(() -> orderService.findByCode(orderB.getOrderCode()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @WithMockUser(username = "idor-user-b", roles = "CUSTOMER")
    void customerBCanReadOwnOrder() {
        assertThat(orderService.findByCode(orderB.getOrderCode()).getId()).isEqualTo(orderB.getId());
    }

    @Test
    @WithMockUser(username = "idor-admin", roles = "ADMIN")
    void adminCanReadAnyOrder() {
        assertThat(orderService.findByCode(orderA.getOrderCode()).getId()).isEqualTo(orderA.getId());
    }

    @Test
    @WithMockUser(username = "idor-user-a", roles = "CUSTOMER")
    void customerCanReadOwnTicketButNotAnotherCustomerTicket() {
        assertThat(ticketService.findByCode(ticketA.getTicketCode()).getId()).isEqualTo(ticketA.getId());
        assertThatThrownBy(() -> ticketService.findByCode(ticketB.getTicketCode()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @WithMockUser(username = "idor-staff-a", roles = "STAFF")
    void employeeCanReadAssignedParkTicketButNotCrossParkTicket() {
        assertThat(ticketService.findByCode(ticketA.getTicketCode()).getId()).isEqualTo(ticketA.getId());
        assertThatThrownBy(() -> ticketService.findByCode(ticketParkB.getTicketCode()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @WithMockUser(username = "idor-staff-a", roles = "STAFF")
    void employeeCrossParkCheckInIsBlockedWithoutLeakingTicket() {
        assertThatThrownBy(() -> ticketService.checkIn(ticketParkB.getTicketCode()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(ticketRepository.findById(ticketParkB.getId()).orElseThrow().getStatus())
                .isEqualTo(Ticket.TicketStatus.PAID);
    }
}
