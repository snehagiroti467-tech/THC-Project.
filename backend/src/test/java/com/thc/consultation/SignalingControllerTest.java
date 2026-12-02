package com.thc.consultation;

import com.thc.exception.ForbiddenException;
import com.thc.security.CustomUserDetails;
import com.thc.security.Role;
import com.thc.user.User;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class SignalingControllerTest {

    @Test
    void relaysAuthorizedSignalsAndBlocksUnauthorizedParticipants() {
        SimpMessagingTemplate template = mock(SimpMessagingTemplate.class);
        ConsultationService consultationService = mock(ConsultationService.class);
        SignalingController controller = new SignalingController(template, consultationService);

        User user = new User();
        user.setId("u-1");
        user.setEmail("p@thc.in");
        user.setFullName("Patient One");
        user.setRole(Role.PATIENT);
        CustomUserDetails caller = new CustomUserDetails(user);
        var principal = new UsernamePasswordAuthenticationToken(caller, null, caller.getAuthorities());

        when(consultationService.canUserAccessRoom("thc-room-1", "u-1", Role.PATIENT)).thenReturn(true);
        controller.relaySignal("thc-room-1", Map.of("type", "OFFER", "payload", Map.of("sdp", "v=0")), principal);

        verify(template).convertAndSend(eq("/topic/room/thc-room-1"),
                argThat((Object msg) -> msg.toString().contains("OFFER")));

        when(consultationService.canUserAccessRoom("thc-room-2", "u-1", Role.PATIENT)).thenReturn(false);
        assertThatThrownBy(() -> controller.relaySignal("thc-room-2", Map.of("type", "JOIN"), principal))
                .isInstanceOf(ForbiddenException.class);
    }
}
