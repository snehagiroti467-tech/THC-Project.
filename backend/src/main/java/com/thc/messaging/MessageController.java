package com.thc.messaging;

import com.thc.messaging.dto.MessageDto;
import com.thc.messaging.dto.SendMessageRequest;
import com.thc.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/messages")
@Tag(name = "Communication Portal (J23-E04)", description = "Threaded consultation chat, read receipts, and attachments")
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    @GetMapping("/consultation/{consultationId}")
    @Operation(summary = "Fetch threaded messages for a consultation (FR-4.3)")
    public ResponseEntity<List<MessageDto>> getThread(@PathVariable String consultationId) {
        return ResponseEntity.ok(messageService.getThread(consultationId, SecurityUtils.currentUser()));
    }

    @PostMapping("/consultation/{consultationId}")
    @Operation(summary = "Send a text message in a consultation thread (FR-4.3)")
    public ResponseEntity<MessageDto> sendText(
            @PathVariable String consultationId,
            @Valid @RequestBody SendMessageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(messageService.sendMessage(consultationId, request.body(), null, SecurityUtils.currentUser()));
    }

    @PostMapping(value = "/consultation/{consultationId}/attachment", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Send a message with an uploaded file attachment (FR-4.3)")
    public ResponseEntity<MessageDto> sendWithAttachment(
            @PathVariable String consultationId,
            @RequestParam(value = "body", required = false) String body,
            @RequestPart("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(messageService.sendMessage(consultationId, body, file, SecurityUtils.currentUser()));
    }

    @PostMapping("/consultation/{consultationId}/read")
    @Operation(summary = "Mark unread messages in a thread as read (read receipts)")
    public ResponseEntity<Map<String, Integer>> markRead(@PathVariable String consultationId) {
        int updated = messageService.markRead(consultationId, SecurityUtils.currentUser());
        return ResponseEntity.ok(Map.of("markedRead", updated));
    }

    @GetMapping("/{messageId}/attachment")
    @Operation(summary = "Download a consultation message attachment")
    public ResponseEntity<byte[]> downloadAttachment(@PathVariable String messageId) {
        var dl = messageService.downloadAttachment(messageId, SecurityUtils.currentUser());
        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        try {
            if (dl.mimeType() != null) {
                mediaType = MediaType.parseMediaType(dl.mimeType());
            }
        } catch (Exception ignored) {
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + dl.filename() + "\"")
                .contentType(mediaType)
                .body(dl.data());
    }
}
