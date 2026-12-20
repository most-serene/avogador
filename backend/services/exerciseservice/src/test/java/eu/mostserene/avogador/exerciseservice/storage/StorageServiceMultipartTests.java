package eu.mostserene.avogador.exerciseservice.storage;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.MediaType;
import org.springframework.util.MultiValueMap;

import java.io.File;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StorageServiceMultipartTests {
    @Test
    void getMultipartRequest_setsMultipartHeaderAndFilePart() throws Exception {
        File file = Files.createTempFile("avogador-multipart", ".txt").toFile();
        try {
            HttpEntity<MultiValueMap<String, Object>> request = new StorageServiceImpl().getMultipartRequest(file);

            assertEquals(MediaType.MULTIPART_FORM_DATA, request.getHeaders().getContentType());
            assertTrue(request.getBody() != null && request.getBody().containsKey("file"));
        } finally {
            Files.deleteIfExists(file.toPath());
        }
    }
}
