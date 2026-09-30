package com.smartpark.event;

public final class EventTopics {
    public static final String PAYMENT_SUCCESS = "payment.success";
    public static final String TICKET_ISSUED = "ticket.issued";
    public static final String NOTIFICATION_EMAIL = "notification.email";
    public static final String AUDIT_PAYMENT = "audit.payment";
    public static final String ANALYTICS_ORDER = "analytics.order";
    public static final String TICKET_USED = "ticket.used";
    public static final String MAINTENANCE_CREATED = "maintenance.created";
    public static final String INCIDENT_CREATED = "incident.created";
    public static final String ORDER_CANCELLED = "order.cancelled";
    public static final String RESERVATION_EXPIRED = "reservation.expired";
    private EventTopics() {}
}
