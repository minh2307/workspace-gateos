package com.smartpark.event.outbox;

import com.smartpark.domain.customer.entity.Customer;
import com.smartpark.domain.order.entity.*;
import com.smartpark.domain.ticket.entity.Ticket;
import com.smartpark.event.EventTopics;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal; import java.util.List;
import static org.mockito.Mockito.*;

class PaymentEventFactoryTest {
 @Test void createsDedicatedEventsInsideCallerTransaction(){
  OutboxService outbox=mock(OutboxService.class); var factory=new PaymentEventFactory(outbox);
  var customer=Customer.builder().id(3L).build(); var order=Order.builder().id(2L).orderCode("ORD-2").customer(customer).build();
  var payment=Payment.builder().id(1L).paymentCode("PAY-1").amount(BigDecimal.TEN).build();
  var ticket=Ticket.builder().id(4L).ticketCode("T-4").customer(customer).build();
  factory.paymentSucceeded(payment,order,List.of(ticket));
  verify(outbox).append(eq(EventTopics.PAYMENT_SUCCESS),eq("payment.success"),eq("Payment"),eq(1L),anyMap());
  verify(outbox).append(eq(EventTopics.NOTIFICATION_EMAIL),eq("notification.email.requested"),eq("Order"),eq(2L),anyMap());
  verify(outbox).append(eq(EventTopics.AUDIT_PAYMENT),anyString(),eq("Payment"),eq(1L),anyMap());
  verify(outbox).append(eq(EventTopics.ANALYTICS_ORDER),anyString(),eq("Order"),eq(2L),anyMap());
  verify(outbox).append(eq(EventTopics.TICKET_ISSUED),eq("ticket.issued"),eq("Ticket"),eq(4L),anyMap());
 }
}
