package com.smartpark.event;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.*;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.util.backoff.ExponentialBackOff;

@Configuration
public class KafkaEventConfiguration {
 @Bean NewTopic paymentSuccess(){return topic(EventTopics.PAYMENT_SUCCESS);}@Bean NewTopic ticketIssued(){return topic(EventTopics.TICKET_ISSUED);}
 @Bean NewTopic notificationEmail(){return topic(EventTopics.NOTIFICATION_EMAIL);}@Bean NewTopic auditPayment(){return topic(EventTopics.AUDIT_PAYMENT);}
 @Bean NewTopic analyticsOrder(){return topic(EventTopics.ANALYTICS_ORDER);}
 @Bean NewTopic ticketUsed(){return topic(EventTopics.TICKET_USED);}@Bean NewTopic maintenanceCreated(){return topic(EventTopics.MAINTENANCE_CREATED);}
 @Bean NewTopic incidentCreated(){return topic(EventTopics.INCIDENT_CREATED);}@Bean NewTopic orderCancelled(){return topic(EventTopics.ORDER_CANCELLED);}
 @Bean NewTopic reservationExpired(){return topic(EventTopics.RESERVATION_EXPIRED);}
 @Bean NewTopic paymentDlt(){return topic(EventTopics.PAYMENT_SUCCESS+".DLT");}@Bean NewTopic ticketDlt(){return topic(EventTopics.TICKET_ISSUED+".DLT");}
 @Bean NewTopic emailDlt(){return topic(EventTopics.NOTIFICATION_EMAIL+".DLT");}@Bean NewTopic auditDlt(){return topic(EventTopics.AUDIT_PAYMENT+".DLT");}
 @Bean NewTopic analyticsDlt(){return topic(EventTopics.ANALYTICS_ORDER+".DLT");}
 @Bean NewTopic ticketUsedDlt(){return topic(EventTopics.TICKET_USED+".DLT");}@Bean NewTopic maintenanceCreatedDlt(){return topic(EventTopics.MAINTENANCE_CREATED+".DLT");}
 @Bean NewTopic incidentCreatedDlt(){return topic(EventTopics.INCIDENT_CREATED+".DLT");}@Bean NewTopic orderCancelledDlt(){return topic(EventTopics.ORDER_CANCELLED+".DLT");}
 @Bean NewTopic reservationExpiredDlt(){return topic(EventTopics.RESERVATION_EXPIRED+".DLT");}
 private NewTopic topic(String name){return TopicBuilder.name(name).partitions(3).replicas(1).build();}
 @Bean DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<Object,Object> template,MeterRegistry metrics){
   var recoverer=new DeadLetterPublishingRecoverer(template,(record,error)->new TopicPartition(record.topic()+".DLT",record.partition()));
   var backoff=new ExponentialBackOff(1000,2);backoff.setMaxInterval(10000);backoff.setMaxElapsedTime(30000);
   var handler=new DefaultErrorHandler(recoverer,backoff);handler.setRetryListeners((r,e,a)->metrics.counter("consumer_retry","topic",r.topic()).increment());return handler;
 }
}
