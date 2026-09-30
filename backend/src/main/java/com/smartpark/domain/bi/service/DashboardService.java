package com.smartpark.domain.bi.service;

import com.smartpark.domain.order.repository.OrderRepository;
import com.smartpark.domain.customer.repository.CustomerRepository;
import com.smartpark.domain.ticket.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final OrderRepository orderRepository;
    private final CustomerRepository customerRepository;
    private final TicketRepository ticketRepository;

    public Map<String, Object> getMetrics() {
        long totalCustomers = customerRepository.count();
        long totalTickets = ticketRepository.count();
        
        BigDecimal totalRevenue = orderRepository.sumTotalAmountByStatus(com.smartpark.domain.order.entity.Order.OrderStatus.PAID);

        Map<String, Object> metrics = new HashMap<>();
        metrics.put("totalRevenue", totalRevenue);
        metrics.put("totalTicketsSold", totalTickets);
        metrics.put("totalActiveUsers", totalCustomers);
        return metrics;
    }
}
