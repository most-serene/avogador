package eu.mostserene.avogador.userservice.websocket;

import eu.mostserene.avogador.userservice.security.AuthService;
import eu.mostserene.avogador.userservice.security.ForbiddenException;
import eu.mostserene.avogador.userservice.users.AuthUserDTO;
import eu.mostserene.avogador.userservice.utils.LoggerColors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.web.socket.config.annotation.*;

import java.security.Principal;
import java.util.List;

@Configuration
@EnableWebSocketMessageBroker
@Order(Ordered.HIGHEST_PRECEDENCE + 99)
@Slf4j
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Autowired
    private AuthService authService;

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.enableSimpleBroker("/users", "/broadcast");
        config.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOriginPatterns("*");
                //.withSockJS()
                //.setSuppressCors(true);
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(clientInboundInterceptor());
    }

    ChannelInterceptor clientInboundInterceptor() {
        return new ChannelInterceptor() {
            @Override
            public Message<?> preSend(@NonNull Message<?> message, @NonNull MessageChannel channel) {
                StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (accessor == null) {
                    return message;
                }

                try {
                    if (StompCommand.CONNECT.equals(accessor.getCommand())
                            || StompCommand.STOMP.equals(accessor.getCommand())) {
                        AuthUserDTO user = getSocketUser(accessor);
                        accessor.setUser(user.toPrincipal());
                    } else {
                        Principal principal = accessor.getUser();
                        if (principal == null) {
                            throw new ForbiddenException("Unauthenticated WebSocket frame");
                        }
                        if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
                            authorizeSubscription(principal, accessor.getDestination());
                        } else if (StompCommand.SEND.equals(accessor.getCommand())) {
                            throw new ForbiddenException("Client SEND frames are not allowed");
                        }
                    }
                } catch (Exception e) {
                    log.error(LoggerColors.error(e.getMessage()));
                    return null;
                }
                return message;
            }
        };
    }

    private AuthUserDTO getSocketUser(StompHeaderAccessor accessor) {
        List<String> nativeHeader = accessor.getNativeHeader("token");
        if (nativeHeader == null || nativeHeader.isEmpty()) {
            throw new RuntimeException("WebSocket token is missing");
        }
        return authService.decodeWebSocketToken(nativeHeader.get(0));
    }

    private void authorizeSubscription(Principal principal, String destination) {
        if (destination == null) {
            throw new ForbiddenException("WebSocket destination is missing");
        }

        String userId = principal.getName();
        if ("/broadcast".equals(destination) || isOwnUserDestination(destination, userId)) {
            return;
        }
        throw new ForbiddenException(userId + " tried subscribing to " + destination);
    }

    private boolean isOwnUserDestination(String destination, String userId) {
        String userPrefix = "/users/" + userId;
        return userPrefix.equals(destination) || destination.startsWith(userPrefix + "/");
    }

}
