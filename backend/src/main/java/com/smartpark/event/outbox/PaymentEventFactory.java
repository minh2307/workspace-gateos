package com.smartpark.event.outbox;

import com.smartpark.domain.order.entity.Order;
import com.smartpark.domain.order.entity.Payment;
import com.smartpark.domain.ticket.entity.Ticket;
import com.smartpark.event.EventTopics;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;
import java.util.*;

@Component @RequiredArgsConstructor
public class PaymentEventFactory {
    private final OutboxService outbox;
    public void paymentSucceeded(Payment payment, Order order, List<Ticket> tickets) {
        Map<String,Object> base=new LinkedHashMap<>();
        base.put("paymentId",payment.getId()); base.put("paymentCode",payment.getPaymentCode());
        base.put("orderId",order.getId()); base.put("orderCode",order.getOrderCode());
        base.put("customerId",order.getCustomer()==null?null:order.getCustomer().getId());
        base.put("amount",payment.getAmount()); base.put("currency","VND"); base.put("occurredAt",LocalDateTime.now().toString());
        tickets.stream()
                .map(Ticket::getTicketType)
                .filter(Objects::nonNull)
                .map(ticketType -> ticketType.getPark())
                .filter(Objects::nonNull)
                .findFirst()
                .ifPresent(park -> {
                    base.put("parkId", park.getCode());
                    base.put("parkName", park.getName());
                });
        if(payment.getPaymentMethod()!=null){
            base.put("paymentMethodCode",payment.getPaymentMethod().getCode());
            base.put("paymentMethodName",payment.getPaymentMethod().getName());
            base.put("paymentProvider",payment.getPaymentMethod().getProvider());
        }
        base.put("ticketIds",tickets.stream().map(Ticket::getId).filter(Objects::nonNull).toList());
        outbox.append(EventTopics.PAYMENT_SUCCESS,"payment.success","Payment",payment.getId(),base);
        outbox.append(EventTopics.NOTIFICATION_EMAIL,"notification.email.requested","Order",order.getId(),base);
        outbox.append(EventTopics.AUDIT_PAYMENT,"payment.audit.requested","Payment",payment.getId(),base);
        outbox.append(EventTopics.ANALYTICS_ORDER,"order.paid","Order",order.getId(),base);
        for(Ticket ticket:tickets){
            Map<String,Object> ticketPayload=new LinkedHashMap<>();
            ticketPayload.put("ticketId",ticket.getId()); ticketPayload.put("ticketCode",ticket.getTicketCode());
            ticketPayload.put("orderId",order.getId()); ticketPayload.put("orderCode",order.getOrderCode());
            ticketPayload.put("customerId",order.getCustomer()==null?null:order.getCustomer().getId());
            ticketPayload.put("occurredAt",LocalDateTime.now().toString()); ticketPayload.put("quantity",1);
            if(ticket.getTicketType()!=null){
                ticketPayload.put("ticketTypeId",ticket.getTicketType().getId());
                ticketPayload.put("ticketTypeName",ticket.getTicketType().getName());
                ticketPayload.put("unitPrice",ticket.getTicketType().getStandardPrice());
                if(ticket.getTicketType().getPark()!=null){
                    ticketPayload.put("parkId",ticket.getTicketType().getPark().getCode());
                    ticketPayload.put("parkName",ticket.getTicketType().getPark().getName());
                }
            }
            outbox.append(EventTopics.TICKET_ISSUED,"ticket.issued","Ticket",ticket.getId(),ticketPayload);
        }
    }
}
