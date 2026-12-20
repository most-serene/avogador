package eu.mostserene.avogador.userservice.websocket;

import eu.mostserene.avogador.userservice.security.AuthService;
import eu.mostserene.avogador.userservice.users.AuthUserDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.test.util.ReflectionTestUtils;

import java.security.Principal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WebSocketConfigTests {
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OTHER_USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID SUBMISSION_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final String VALID_TOKEN = "valid-websocket-token";

    private AuthService authService;
    private ChannelInterceptor interceptor;
    private AuthUserDTO user;
    private Principal principal;
    private MessageChannel channel;

    @BeforeEach
    void setup() {
        authService = mock(AuthService.class);
        channel = mock(MessageChannel.class);
        WebSocketConfig config = new WebSocketConfig();
        ReflectionTestUtils.setField(config, "authService", authService);
        interceptor = config.clientInboundInterceptor();

        user = new AuthUserDTO(USER_ID, "student@stud.unive.it", "Andy", "Bernard", false, false);
        principal = user.toPrincipal();
        when(authService.decodeWebSocketToken(VALID_TOKEN)).thenReturn(user);
    }

    @Test
    void connectWithValidTokenAuthenticatesAndStoresPrincipal() {
        Message<?> result = interceptor.preSend(frame(StompCommand.CONNECT, null, VALID_TOKEN, null), channel);

        assertNotNull(result);
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(result, StompHeaderAccessor.class);
        assertNotNull(accessor);
        assertEquals(USER_ID.toString(), accessor.getUser().getName());
        verify(authService).decodeWebSocketToken(VALID_TOKEN);
    }

    @Test
    void stompFrameWithValidTokenAuthenticatesAndStoresPrincipal() {
        Message<?> result = interceptor.preSend(frame(StompCommand.STOMP, null, VALID_TOKEN, null), channel);

        assertNotNull(result);
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(result, StompHeaderAccessor.class);
        assertNotNull(accessor);
        assertEquals(USER_ID.toString(), accessor.getUser().getName());
        verify(authService).decodeWebSocketToken(VALID_TOKEN);
    }

    @Test
    void connectWithoutTokenIsRejected() {
        assertNull(interceptor.preSend(frame(StompCommand.CONNECT, null, null, null), channel));
        verifyNoInteractions(authService);
    }

    @Test
    void subscribeWithoutAuthenticatedPrincipalIsRejected() {
        assertNull(interceptor.preSend(frame(StompCommand.SUBSCRIBE, "/users/" + USER_ID, null, null), channel));
        verifyNoInteractions(authService);
    }

    @Test
    void subscribeToOwnUserTopicIsAllowedWithoutTokenHeader() {
        assertNotNull(interceptor.preSend(frame(StompCommand.SUBSCRIBE, "/users/" + USER_ID, null, principal), channel));
        verifyNoInteractions(authService);
    }

    @Test
    void subscribeToOwnScopedResultAndNotificationTopicsIsAllowed() {
        assertNotNull(interceptor.preSend(frame(StompCommand.SUBSCRIBE,
                "/users/" + USER_ID + "/submissions/" + SUBMISSION_ID + "/results", null, principal), channel));
        assertNotNull(interceptor.preSend(frame(StompCommand.SUBSCRIBE,
                "/users/" + USER_ID + "/trials/" + SUBMISSION_ID + "/similarity-report", null, principal), channel));
    }

    @Test
    void subscribeToBroadcastIsAllowed() {
        assertNotNull(interceptor.preSend(frame(StompCommand.SUBSCRIBE, "/broadcast", null, principal), channel));
    }

    @Test
    void subscribeToOtherUserTopicIsRejected() {
        assertNull(interceptor.preSend(frame(StompCommand.SUBSCRIBE, "/users/" + OTHER_USER_ID, null, principal), channel));
        assertNull(interceptor.preSend(frame(StompCommand.SUBSCRIBE,
                "/users/" + OTHER_USER_ID + "/trials/" + SUBMISSION_ID + "/similarity-report", null, principal), channel));
    }

    @Test
    void subscribeToMalformedOrUnscopedDestinationsIsRejected() {
        assertNull(interceptor.preSend(frame(StompCommand.SUBSCRIBE, "/", null, principal), channel));
        assertNull(interceptor.preSend(frame(StompCommand.SUBSCRIBE, "/users/" + USER_ID + "-other", null, principal), channel));
        assertNull(interceptor.preSend(frame(StompCommand.SUBSCRIBE, "/" + SUBMISSION_ID + "/results", null, principal), channel));
        assertNull(interceptor.preSend(frame(StompCommand.SUBSCRIBE, null, null, principal), channel));
    }

    @Test
    void clientSendFramesAreRejected() {
        assertNull(interceptor.preSend(frame(StompCommand.SEND, "/broadcast", null, principal), channel));
        assertNull(interceptor.preSend(frame(StompCommand.SEND, "/users/" + USER_ID, null, principal), channel));
        assertNull(interceptor.preSend(frame(StompCommand.SEND, "/app/anything", null, principal), channel));
    }

    @Test
    void nonSendFrameWithPrincipalDoesNotReauthenticate() {
        assertNotNull(interceptor.preSend(frame(StompCommand.DISCONNECT, null, null, principal), channel));
        verifyNoInteractions(authService);
    }

    private Message<byte[]> frame(StompCommand command, String destination, String token, Principal user) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        if (destination != null) {
            accessor.setDestination(destination);
        }
        if (token != null) {
            accessor.addNativeHeader("token", token);
        }
        if (user != null) {
            accessor.setUser(user);
        }
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}
