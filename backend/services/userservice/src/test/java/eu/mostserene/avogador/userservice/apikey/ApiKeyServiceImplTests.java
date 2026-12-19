package eu.mostserene.avogador.userservice.apikey;

import com.google.common.hash.Hashing;
import eu.mostserene.avogador.userservice.users.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApiKeyServiceImplTests {
    private ApiKeyRepository repository;
    private ApiKeyServiceImpl service;
    private User user;

    @BeforeEach
    void setup() {
        repository = mock(ApiKeyRepository.class);
        service = new ApiKeyServiceImpl();
        ReflectionTestUtils.setField(service, "apiKeyRepository", repository);
        user = new User("student@stud.unive.it", "Andy", "Bernard");
        when(repository.findByUserAndName(any(), any())).thenReturn(Optional.empty());
    }

    @Test
    void generateApiKeyUsesSecureRandomUrlSafeValueAndStoresItsHash() {
        Timestamp expiration = Timestamp.from(Instant.now().plusSeconds(3600));

        String first = service.generateApiKey(user, "first", expiration);
        String second = service.generateApiKey(user, "second", expiration);

        assertNotEquals(first, second);
        assertTrue(first.matches("^[A-Za-z0-9_-]{43}$"));
        assertTrue(second.matches("^[A-Za-z0-9_-]{43}$"));

        ArgumentCaptor<ApiKey> captor = ArgumentCaptor.forClass(ApiKey.class);
        verify(repository, times(2)).save(captor.capture());
        ApiKey savedFirst = captor.getAllValues().get(0);
        assertEquals(Hashing.sha256().hashString(first, StandardCharsets.UTF_8).toString(), savedFirst.getKeyHash());
        assertEquals("first", savedFirst.getName());
        assertEquals(user, savedFirst.getUser());
    }

    @Test
    void generateApiKeyRejectsDuplicateName() {
        Timestamp expiration = Timestamp.from(Instant.now().plusSeconds(3600));
        when(repository.findByUserAndName(user, "duplicate")).thenReturn(Optional.of(new ApiKey()));

        assertThrows(AlreadyExistingKeyException.class, () -> service.generateApiKey(user, "duplicate", expiration));
        verify(repository, never()).save(any());
    }
}
