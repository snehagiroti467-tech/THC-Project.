package com.thc.messaging.dto;

import com.thc.messaging.Message;
import com.thc.security.Role;
import java.time.Instant;

public record MessageDto(
        String id,
        String consultationId,
        String senderUserId,
        String senderName,
        Role senderRole,
        String receiverUserId,
        String body,
        String attachmentName,
        String attachmentMimeType,
        Long attachmentSize,
        boolean hasAttachment,
        boolean read,
        Instant readAt,
        Instant sentAt
) {
    public static MessageDto from(Message m) {
        return new MessageDto(
                m.getId(),
                m.getConsultationId(),
                m.getSenderUserId(),
                m.getSenderName(),
                m.getSenderRole(),
                m.getReceiverUserId(),
                m.getBody(),
                m.getAttachmentName(),
                m.getAttachmentMimeType(),
                m.getAttachmentSize(),
                m.getAttachmentId() != null,
                m.isRead(),
                m.getReadAt(),
                m.getSentAt()
        );
    }
}
