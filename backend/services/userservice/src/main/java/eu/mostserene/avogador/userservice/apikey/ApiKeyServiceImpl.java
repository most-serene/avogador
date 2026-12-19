package eu.mostserene.avogador.userservice.apikey;

import com.google.common.hash.Hashing;
import eu.mostserene.avogador.userservice.users.User;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ApiKeyServiceImpl implements ApiKeyService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int API_KEY_BYTES = 32;

    @Autowired
    private ApiKeyRepository apiKeyRepository;


    @Override
    public Optional<ApiKey> getApiKey(UUID apikeyId) {
        return apiKeyRepository.findById(apikeyId);
    }

    @Override
    public Optional<ApiKey> getApiKeyByName(User user, String name) {
        return apiKeyRepository.findByUserAndName(user, name);
    }

    @Override
    public List<ApiKey> getApiKeyByUser(User user) {
        return apiKeyRepository.findByUser(user);
    }

    @Override
    public Optional<ApiKey> getApiKeyByHash(String hash) {
        Optional<ApiKey> apiKeyOptional = apiKeyRepository.findByKeyHash(hash);

        if (apiKeyOptional.isPresent() && apiKeyOptional.get()
                .getExpirationTimestamp().compareTo(Timestamp.from(Instant.now())) < 0) {
            deleteApiKey(apiKeyOptional.get());
            return Optional.empty();
        }
        return apiKeyOptional;
    }

    @Override
    @Transactional
    public String generateApiKey(User user, String name, Timestamp expiration) {
        if (apiKeyRepository.findByUserAndName(user, name).isPresent()) {
            throw new AlreadyExistingKeyException();
        }
        byte[] keyBytes = new byte[API_KEY_BYTES];
        SECURE_RANDOM.nextBytes(keyBytes);
        String key = Base64.getUrlEncoder().withoutPadding().encodeToString(keyBytes);
        apiKeyRepository.save(new ApiKey(user, name, Hashing.sha256()
                .hashString(key, StandardCharsets.UTF_8)
                .toString(), expiration)
        );
        return key;
    }

    @Override
    @Transactional
    public void deleteApiKey(ApiKey apiKey) {
        apiKeyRepository.delete(apiKey);
    }
}
