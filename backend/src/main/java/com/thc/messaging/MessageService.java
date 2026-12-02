package com.thc.messaging;

import com.mongodb.client.result.UpdateResult;
import com.thc.consultation.Consultation;
import com.thc.consultation.ConsultationRepository;
import com.thc.consultation.ConsultationService;
import com.thc.exception.BadRequestException;
import com.thc.exception.ResourceNotFoundException;
import com.thc.messaging.dto.MessageDto;
import com.thc.security.CustomUserDetails;
import com.thc.security.Role;
import com.thc.user.User;
import com.thc.user.UserRepository;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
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
    private final MongoTemplate mongoTemplate;
    private final SimpMessagingTemplate messagingTemplate;

    public MessageService(
            MessageRepository messageRepository,
            ConsultationRepository consultationRepository,
            ConsultationService consultationService,
            UserRepository userRepository,
            AttachmentStorageService attachmentStorageService,
            MongoTemplate mongoTemplate,
            SimpMessagingTemplate messagingTemplate) {
        this.messageRepository = messageRepository;
        this.consultationRepository = consultationRepository;
        this.consultationService = consultationService;
        this.userRepository = userRepository;
        this.attachmentStorageService = attachmentStorageService;
        this.mongoTemplate = mongoTemplate;
        this.messagingTemplate = messagingTemplate;
    }

    public List<MessageDto> getThread(String consultationId, CustomUserDetails caller) {
        Consultation consultation = consultationRepository.findById(consultationId)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found"));
        consultationService.assertParticipantOrAdmin(consultation, caller);
        return messageRepository.findByConsultationIdOrderBySentAtAsc(consultationId)
                .stream()
                .map(MessageDto::from)
                .toList();
    }

    public MessageDto sendMessage(String consultationId, String body, MultipartFile file, CustomUserDetails caller) {
        Consultation consultation = consultationRepository.findById(consultationId)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found"));
        consultationService.assertParticipantOrAdmin(consultation, caller);

        boolean hasFile = file != null && !file.isEmpty();
        if ((body == null || body.isBlank()) && !hasFile) {
            throw new BadRequestException("Message body or attachment is required");
        }

        User sender = userRepository.findById(caller.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Sender user not found"));
        String receiverUserId = sender.getId().equals(consultation.getPatientUserId())
                ? consultation.getDoctorUserId()
                : consultation.getPatientUserId();

        Message msg = new Message();
        msg.setConsultationId(consultation.getId());
        msg.setSenderUserId(sender.getId());
        msg.setSenderName(sender.getFullName());
        msg.setSenderRole(sender.getRole());
        msg.setReceiverUserId(receiverUserId);
        msg.setBody(body != null && !body.isBlank() ? body.trim() : "[Attachment]");

        if (hasFile) {
            MessageAttachment stored = attachmentStorageService.store(consultation.getId(), file);
            msg.setAttachmentId(stored.getId());
            msg.setAttachmentName(stored.getFilename());
            msg.setAttachmentMimeType(stored.getMimeType());
            msg.setAttachmentSize(stored.getSize());
        }

        Message saved = messageRepository.save(msg);
        MessageDto dto = MessageDto.from(saved);
        messagingTemplate.convertAndSend("/topic/chat/" + consultationId, dto);
        return dto;
    }

    public int markRead(String consultationId, CustomUserDetails caller) {
        Consultation consultation = consultationRepository.findById(consultationId)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found"));
        consultationService.assertParticipantOrAdmin(consultation, caller);
        Instant now = Instant.now();

        Query unreadQuery = new Query(new Criteria().andOperator(
                Criteria.where("consultationId").is(consultationId),
                Criteria.where("receiverUserId").is(caller.getUserId()),
                Criteria.where("read").is(false)
        ));
        UpdateResult result = mongoTemplate.updateMulti(
                unreadQuery,
                new Update().set("read", true).set("readAt", now),
                Message.class
        );
        int updated = (int) result.getModifiedCount();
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

    public AttachmentDownload downloadAttachment(String messageId, CustomUserDetails caller) {
        Message msg = messageRepository.findById(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Message not found"));
        Consultation consultation = consultationRepository.findById(msg.getConsultationId())
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found"));
        if (caller.getRole() != Role.ADMIN) {
            consultationService.assertParticipantOrAdmin(consultation, caller);
        }
        if (msg.getAttachmentId() == null) {
            throw new ResourceNotFoundException("This message has no attachment");
        }
        MessageAttachment attachment = attachmentStorageService.load(msg.getAttachmentId());
        return new AttachmentDownload(attachment.getFilename(), attachment.getMimeType(), attachment.getData());
    }

    public record AttachmentDownload(String filename, String mimeType, byte[] data) {
    }
}
