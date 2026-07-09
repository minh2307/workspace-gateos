package com.smartpark.domain.ticket.service;

import com.smartpark.common.exception.BusinessException;
import com.smartpark.domain.ticket.entity.Ticket;
import com.smartpark.domain.ticket.entity.TicketType;
import com.smartpark.domain.ticket.repository.TicketRepository;
import com.smartpark.domain.ticket.repository.TicketTypeRepository;
import com.smartpark.domain.customer.entity.Customer;
import com.smartpark.domain.customer.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TicketService {

    private final TicketRepository ticketRepository;
    private final TicketTypeRepository ticketTypeRepository;
    private final CustomerRepository customerRepository;

    @Transactional(readOnly = true)
    public Page<Ticket> findAll(Pageable pageable) {
        return ticketRepository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public Ticket findById(Long id) {
        return ticketRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Vé không tồn tại: " + id));
    }

    @Transactional(readOnly = true)
    public Ticket findByCode(String code) {
        return ticketRepository.findByTicketCode(code)
                .orElseThrow(() -> new BusinessException("Mã vé không tồn tại: " + code));
    }

    @Transactional
    public Ticket issueTicket(Long customerId, Long ticketTypeId) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new BusinessException("Khách hàng không tồn tại: " + customerId));
        TicketType type = ticketTypeRepository.findById(ticketTypeId)
                .orElseThrow(() -> new BusinessException("Loại vé không tồn tại: " + ticketTypeId));

        Ticket ticket = Ticket.builder()
                .customer(customer)
                .ticketType(type)
                .ticketCode(UUID.randomUUID().toString())
                .status(Ticket.TicketStatus.UNUSED)
                // validDate would normally depend on logic, setting a default or requiring it from DTO
                .validDate(java.time.LocalDate.now())
                .build();

        return ticketRepository.save(ticket);
    }

    @Transactional
    public Ticket checkIn(String ticketCode) {
        Ticket ticket = findByCode(ticketCode);
        if (ticket.getStatus() != Ticket.TicketStatus.UNUSED) {
            throw new BusinessException("Vé này không hợp lệ hoặc đã được sử dụng.");
        }
        if (ticket.getValidDate().isBefore(java.time.LocalDate.now())) {
            throw new BusinessException("Vé đã hết hạn.");
        }
        
        ticket.setStatus(Ticket.TicketStatus.USED);
        return ticketRepository.save(ticket);
    }
}
