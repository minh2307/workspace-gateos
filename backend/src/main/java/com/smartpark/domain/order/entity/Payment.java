package com.smartpark.domain.order.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Bảng payments - giao dịch thanh toán cho từng đơn hàng.
 * SRS schema: (id, order_id, payment_method_id, transaction_reference, amount, status, payment_time)
 * MODULE 20: BR-PAY-01: Webhook phải kiểm tra chữ ký checksum trước khi cập nhật trạng thái.
 */
@Entity
@Table(name = "payments")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_method_id", nullable = false)
    private PaymentMethod paymentMethod;

    @Column(length = 20) private String provider;
    @Column(name = "payment_code", length = 50) private String paymentCode;
    @Column(name = "payos_order_code") private Long payosOrderCode;
    @Column(name = "payment_link_id", length = 100) private String paymentLinkId;
    @Column(name = "checkout_url", length = 500) private String checkoutUrl;
    @Column(name = "qr_code", length = 4096) private String qrCode;
    @Column(name = "payment_description", length = 25) private String paymentDescription;
    @Column(name = "recipient_bin", length = 20) private String recipientBin;
    @Column(name = "recipient_account_number", length = 50) private String recipientAccountNumber;
    @Column(name = "recipient_account_name", length = 255) private String recipientAccountName;

    /**
     * Mã tham chiếu giao dịch từ cổng thanh toán.
     * BR-PAY-01: dùng để đối soát checksum webhook.
     */
    @Column(name = "transaction_reference", length = 100)
    private String transactionReference;

    @Column(name = "provider_transaction_id", length = 100)
    private String providerTransactionId;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3) @Builder.Default
    private String currency = "VND";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private PaymentStatus status = PaymentStatus.PENDING;

    @Column(name = "payment_time")
    private LocalDateTime paymentTime;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    public enum PaymentStatus { PENDING, PROCESSING, SUCCESS, FAILED, EXPIRED, CANCELLED, REFUNDED, MANUAL_REVIEW }
}
