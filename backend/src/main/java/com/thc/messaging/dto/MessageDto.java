package com.thc.messaging.dto;

import com.thc.messaging.Message;
import com.thc.security.Role;
import java.time.Instant;

public record MessageDto(
        Long id,
        Long consultationId,
        Long senderUserId,
        String senderName,
        Role senderRole,
        Long receiverUserId,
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
                m.getConsultation().getId(),
                m.getSender().getId(),
                m.getSender().getFullName(),
                m.getSender().getRole(),
                m.getReceiver().getId(),
                m.getBody(),
                m.getAttachmentName(),
                m.getAttachmentMimeType(),
                m.getAttachmentSize(),
                m.getAttachmentStorageKey() != null,
                m.isRead(),
                m.getReadAt(),
                m.getSentAt()
        );
    }
}
