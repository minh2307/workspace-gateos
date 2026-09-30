package com.smartpark.domain.notification.email;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;

@Component
public class TicketQrCodeService {
    public byte[] png(String ticketCode) {
        try {
            BitMatrix matrix = new QRCodeWriter().encode(ticketCode, BarcodeFormat.QR_CODE, 280, 280);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", output);
            return output.toByteArray();
        } catch (Exception exception) {
            throw new EmailDeliveryException("TICKET_QR_RENDER_FAILED", false, "Ticket QR rendering failed", exception);
        }
    }
}
