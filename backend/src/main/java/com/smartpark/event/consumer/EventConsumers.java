package com.smartpark.event.consumer;

import com.fasterxml.jackson.databind.*;
import com.smartpark.domain.audit.entity.AuditLog;
import com.smartpark.domain.audit.repository.AuditLogRepository;
import com.smartpark.domain.notification.email.EmailNotificationService;
import com.smartpark.domain.order.repository.OrderRepository;
import com.smartpark.event.EventTopics;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Component @RequiredArgsConstructor @Slf4j
public class EventConsumers {
 private final ObjectMapper mapper; private final IdempotentConsumer idempotency; private final OrderRepository orders;
 private final EmailNotificationService emails; private final AuditLogRepository audits; private final MeterRegistry metrics;

 @KafkaListener(topics=EventTopics.NOTIFICATION_EMAIL,groupId="smartpark-email")
 public void email(String json,@Header("event_id")String id,@Header("event_type")String type){
   JsonNode p=read(json); idempotency.execute(id,"email",type,()->{emails.enqueuePaymentConfirmation(
       orders.findByOrderCode(p.path("orderCode").asText()).orElseThrow()); audits.save(AuditLog.builder().action("EMAIL_QUEUED")
       .targetTable("email_notifications").recordId(p.path("orderId").asLong()).newValues(json).build());});
 }
 @KafkaListener(topics=EventTopics.AUDIT_PAYMENT,groupId="smartpark-audit")
 public void audit(String json,@Header("event_id")String id,@Header("event_type")String type){
   JsonNode p=read(json); idempotency.execute(id,"audit",type,()->{
     audits.save(AuditLog.builder().action("PAYMENT_SUCCESS").targetTable("payments").recordId(p.path("paymentId").asLong()).newValues(json).build());
     audits.save(AuditLog.builder().action("ORDER_PAID").targetTable("orders").recordId(p.path("orderId").asLong()).newValues(json).build());
     audits.save(AuditLog.builder().action("RESERVATION_CONFIRMED").targetTable("ticket_inventory_reservations").recordId(p.path("orderId").asLong()).newValues(json).build());});
 }
 @KafkaListener(topics=EventTopics.ANALYTICS_ORDER,groupId="smartpark-analytics")
 public void analytics(String json,@Header("event_id")String id,@Header("event_type")String type){
   idempotency.execute(id,"analytics",type,()->metrics.counter("analytics_order_consumed_total").increment());
 }
 @KafkaListener(topics=EventTopics.PAYMENT_SUCCESS,groupId="smartpark-loyalty")
 public void loyalty(String json,@Header("event_id")String id,@Header("event_type")String type){
   idempotency.execute(id,"loyalty",type,()->metrics.counter("loyalty_payment_consumed_total").increment());
 }
 @KafkaListener(topics=EventTopics.TICKET_ISSUED,groupId="smartpark-ticket-audit")
 public void ticket(String json,@Header("event_id")String id,@Header("event_type")String type){
   JsonNode p=read(json); idempotency.execute(id,"ticket-audit",type,()->audits.save(AuditLog.builder().action("TICKET_ISSUED")
       .targetTable("tickets").recordId(p.path("ticketId").asLong()).newValues(json).build()));
 }
 private JsonNode read(String json){try{return mapper.readTree(json);}catch(Exception e){throw new IllegalArgumentException("Invalid event JSON",e);}}
}
