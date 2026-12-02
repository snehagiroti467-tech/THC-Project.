package com.thc.consultation;

import com.thc.consultation.dto.SignalMessage;
import com.thc.exception.ForbiddenException;
import com.thc.security.CustomUserDetails;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.time.Instant;
import java.util.Map;

@Controller
public class SignalingController {

    private final SimpMessagingTemplate messagingTemplate;
    private final ConsultationService consultationService;

    public SignalingController(SimpMessagingTemplate messagingTemplate, ConsultationService consultationService) {
        this.messagingTemplate = messagingTemplate;
        this.consultationService = consultationService;
    }

    @MessageMapping("/signal/{roomToken}")
    public void relaySignal(
            @DestinationVariable String roomToken,
            @Payload Map<String, Object> incoming,
            Principal principal) {
        if (!(principal instanceof UsernamePasswordAuthenticationToken auth)
                || !(auth.getPrincipal() instanceof CustomUserDetails caller)) {
            throw new ForbiddenException("Unauthenticated WebRTC signaling frame");
        }
        if (!consultationService.canUserAccessRoom(roomToken, caller.getUserId(), caller.getRole())) {
            throw new ForbiddenException("Access denied to consultation room " + roomToken);
        }

        String type = String.valueOf(incoming.getOrDefault("type", "SIGNAL"));
        @SuppressWarnings("unchecked")
        Map<String, Object> payload = incoming.get("payload") instanceof Map<?, ?> map
                ? (Map<String, Object>) map
                : Map.of();

        SignalMessage message = new SignalMessage(
                type,
                caller.getUserId(),
                caller.getFullName(),
                caller.getRole().name(),
                payload,
                Instant.now()
        );
        messagingTemplate.convertAndSend("/topic/room/" + roomToken, message);
    }
}
