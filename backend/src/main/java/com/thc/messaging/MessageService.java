package com.thc.messaging;

import com.thc.consultation.Consultation;
import com.thc.consultation.ConsultationRepository;
import com.thc.consultation.ConsultationService;
import com.thc.exception.BadRequestException;
import com.thc.exception.ForbiddenException;
import com.thc.exception.ResourceNotFoundException;
import com.thc.messaging.dto.MessageDto;
import com.thc.security.CustomUserDetails;
import com.thc.security.Role;
import com.thc.user.User;
import com.thc.user.UserRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
public class MessageService {

    private final MessageRepository messageRepository;
    private final ConsultationRepository consultationRepository;
    private final ConsultationService consultationService;
    private final UserRepository userRepository;
    private final AttachmentStorageService attachmentStorageService;
    private final SimpMessagingTemplate messagingTemplate;

    public MessageService(
            MessageRepository messageRepository,
            ConsultationRepository consultationRepository,
            ConsultationService consultationService,
            UserRepository userRepository,
            AttachmentStorageService attachmentStorageService,
            SimpMessagingTemplate messagingTemplate) {
        this.messageRepository = messageRepository;
        this.consultationRepository = consultationRepository;
        this.consultationService = consultationService;
        this.userRepository = userRepository;
        this.attachmentStorageService = attachmentStorageService;
        this.messagingTemplate = messagingTemplate;
    }

    @Transactional(readOnly = true)
    public List<MessageDto> getThread(Long consultationId, CustomUserDetails caller) {
        Consultation consultation = consultationRepository.findById(consultationId)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found"));
        consultationService.assertParticipantOrAdmin(consultation, caller);
        return messageRepository.findByConsultationIdOrderBySentAtAsc(consultationId)
                .stream()
                .map(MessageDto::from)
                .toList();
    }

    @Transactional
    public MessageDto sendMessage(Long consultationId, String body, MultipartFile file, CustomUserDetails caller) {
        Consultation consultation = consultationRepository.findById(consultationId)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found"));
        consultationService.assertParticipantOrAdmin(consultation, caller);

        boolean hasFile = file != null && !file.isEmpty();
        if ((body == null || body.isBlank()) && !hasFile) {
            throw new BadRequestException("Message body or attachment is required");
        }

        User sender = userRepository.findById(caller.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Sender user not found"));
        User patientUser = consultation.getAppointment().getPatient().getUser();
        User doctorUser = consultation.getAppointment().getDoctor().getUser();
        User receiver = sender.getId().equals(patientUser.getId()) ? doctorUser : patientUser;

        Message msg = new Message();
        msg.setConsultation(consultation);
        msg.setSender(sender);
        msg.setReceiver(receiver);
        msg.setBody(body != null && !body.isBlank() ? body.trim() : "[Attachment]");

        if (hasFile) {
            AttachmentStorageService.StoredAttachment stored = attachmentStorageService.store(file);
            msg.setAttachmentName(stored.originalName());
            msg.setAttachmentMimeType(stored.mimeType());
            msg.setAttachmentSize(stored.size());
            msg.setAttachmentStorageKey(stored.storageKey());
        }

        Message saved = messageRepository.save(msg);
        MessageDto dto = MessageDto.from(saved);
        messagingTemplate.convertAndSend("/topic/chat/" + consultationId, dto);
        return dto;
    }

    @Transactional
    public int markRead(Long consultationId, CustomUserDetails caller) {
        Consultation consultation = consultationRepository.findById(consultationId)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found"));
        consultationService.assertParticipantOrAdmin(consultation, caller);
        Instant now = Instant.now();
        int updated = messageRepository.markUnreadAsRead(consultationId, caller.getUserId(), now);
        if (updated > 0) {
            messagingTemplate.convertAndSend("/topic/chat/" + consultationId, Map.of(
                    "event", "READ_RECEIPT",
                    "consultationId", consultationId,
                    "readerUserId", caller.getUserId(),
                    "readAt", now.toString()
            ));
        }
        return updated;
    }

    @Transactional(readOnly = true)
    public AttachmentDownload downloadAttachment(Long messageId, CustomUserDetails caller) {
        Message msg = messageRepository.findById(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Message not found"));
        if (caller.getRole() != Role.ADMIN) {
            consultationService.assertParticipantOrAdmin(msg.getConsultation(), caller);
        }
        if (msg.getAttachmentStorageKey() == null) {
            throw new ResourceNotFoundException("This message has no attachment");
        }
        byte[] content = attachmentStorageService.load(msg.getAttachmentStorageKey());
        return new AttachmentDownload(msg.getAttachmentName(), msg.getAttachmentMimeType(), content);
    }

    public record AttachmentDownload(String filename, String mimeType, byte[] data) {
    }
}
