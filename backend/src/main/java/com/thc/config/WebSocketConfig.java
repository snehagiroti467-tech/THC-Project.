package com.thc.config;

import com.thc.consultation.ConsultationService;
import com.thc.exception.ForbiddenException;
import com.thc.security.CustomUserDetails;
import com.thc.security.CustomUserDetailsService;
import com.thc.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.util.Arrays;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;
    private final ConsultationService consultationService;
    private final String allowedOrigins;

    public WebSocketConfig(
            JwtService jwtService,
            CustomUserDetailsService userDetailsService,
            ConsultationService consultationService,
            @Value("${app.cors.allowed-origins:http://localhost:5173,http://localhost:4173,http://localhost:3000}") String allowedOrigins) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.consultationService = consultationService;
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic", "/queue");
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        String[] origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toArray(String[]::new);
        registry.addEndpoint("/ws").setAllowedOrigins(origins);
        registry.addEndpoint("/ws-sockjs").setAllowedOrigins(origins).withSockJS();
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (accessor == null) {
                    return message;
                }
                if (StompCommand.CONNECT.equals(accessor.getCommand())) {
                    String authHeader = accessor.getFirstNativeHeader("Authorization");
                    if (authHeader == null) {
                        authHeader = accessor.getFirstNativeHeader("token");
                    }
                    if (authHeader != null && authHeader.startsWith("Bearer ")) {
                        authHeader = authHeader.substring(7);
                    }
                    if (authHeader == null || authHeader.isBlank()) {
                        throw new ForbiddenException("WebSocket JWT token required");
                    }
                    String email = jwtService.extractEmail(authHeader);
                    CustomUserDetails details = (CustomUserDetails) userDetailsService.loadUserByUsername(email);
                    if (!jwtService.isTokenValid(authHeader, details)) {
                        throw new ForbiddenException("Invalid WebSocket JWT token");
                    }
                    accessor.setUser(new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities()));
                } else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
                    String dest = accessor.getDestination();
                    if (dest != null && accessor.getUser() instanceof UsernamePasswordAuthenticationToken auth
                            && auth.getPrincipal() instanceof CustomUserDetails caller) {
                        if (dest.startsWith("/topic/room/")) {
                            String roomToken = dest.substring("/topic/room/".length());
                            if (!consultationService.canUserAccessRoom(roomToken, caller.getUserId(), caller.getRole())) {
                                throw new ForbiddenException("Not authorized to subscribe to video room");
                            }
                        } else if (dest.startsWith("/topic/chat/")) {
                            Long consultationId = Long.parseLong(dest.substring("/topic/chat/".length()));
                            if (!consultationService.canUserAccessConsultation(consultationId, caller.getUserId(), caller.getRole())) {
                                throw new ForbiddenException("Not authorized to subscribe to consultation chat");
                            }
                        }
                    }
                }
                return message;
            }
        });
    }
}
