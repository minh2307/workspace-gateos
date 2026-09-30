package com.smartpark.domain.notification.email;

import java.time.LocalDateTime;

public record EmailNotificationAdminDto(String notificationCode,String businessKey,String recipient,String subject,String templateCode,String referenceType,String referenceId,EmailNotification.Status status,int attempts,int maxRetry,int manualRetryCount,String lastErrorCode,LocalDateTime nextAttemptAt,LocalDateTime sentAt,LocalDateTime createdAt){
    public static EmailNotificationAdminDto from(EmailNotification e){return new EmailNotificationAdminDto(e.getNotificationCode(),e.getBusinessKey(),mask(e.getRecipient()),e.getSubject(),e.getTemplateCode(),e.getReferenceType(),e.getReferenceId(),e.getStatus(),e.getAttempts(),e.getMaxRetry(),e.getManualRetryCount(),e.getLastErrorCode(),e.getNextAttemptAt(),e.getSentAt(),e.getCreatedAt());}
    private static String mask(String email){if(email==null||!email.contains("@"))return "***";String[]p=email.split("@",2);return (p[0].isEmpty()?"*":p[0].substring(0,1)+"***")+"@"+p[1];}
}
