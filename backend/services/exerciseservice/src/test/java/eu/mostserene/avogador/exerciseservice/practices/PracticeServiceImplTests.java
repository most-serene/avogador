package eu.mostserene.avogador.exerciseservice.practices;

import eu.mostserene.avogador.exerciseservice.storage.StorageService;
import eu.mostserene.avogador.exerciseservice.trials.ProgrammingLanguage;
import eu.mostserene.avogador.exerciseservice.utils.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Field;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PracticeServiceImplTests {
    private static final UUID COURSE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OTHER_COURSE_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID PRACTICE_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");

    private PracticeRepository practiceRepository;
    private StorageService storageService;
    private PracticeServiceImpl practiceService;

    @BeforeEach
    void setup() {
        practiceRepository = mock(PracticeRepository.class);
        storageService = mock(StorageService.class);
        practiceService = new PracticeServiceImpl();
        ReflectionTestUtils.setField(practiceService, "practiceRepository", practiceRepository);
        ReflectionTestUtils.setField(practiceService, "storageService", storageService);
    }

    @Test
    void createPracticeIgnoresClientSuppliedIdAndCreatesNewEntity() throws Exception {
        Date start = new Date(System.currentTimeMillis() + 60000);
        Date deadline = new Date(System.currentTimeMillis() + 120000);
        Practice request = new Practice(COURSE_ID, "Practice", true, true, ProgrammingLanguage.JAVA, start, deadline);
        Field id = request.getClass().getSuperclass().getDeclaredField("id");
        id.setAccessible(true);
        id.set(request, PRACTICE_ID);
        when(practiceRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Practice created = practiceService.createPractice(request);

        assertNotSame(request, created);
        assertNull(created.getId());
        assertEquals(COURSE_ID, created.getCourseId());
        assertEquals("Practice", created.getName());
        assertEquals(ProgrammingLanguage.JAVA, created.getLanguage());
        verify(storageService).createTrial(created);
    }

    @Test
    void updatePracticeCopiesAllowedFieldsOntoStoredEntityAndKeepsCourseId() throws Exception {
        Date start = new Date(System.currentTimeMillis() + 60000);
        Date deadline = new Date(System.currentTimeMillis() + 120000);
        Practice stored = new Practice(COURSE_ID, "Stored", false, false, ProgrammingLanguage.JAVA, start, deadline);
        Field storedId = stored.getClass().getSuperclass().getDeclaredField("id");
        storedId.setAccessible(true);
        storedId.set(stored, PRACTICE_ID);

        Practice request = new Practice(OTHER_COURSE_ID, "Updated", true, true, ProgrammingLanguage.PYTHON, start, deadline);
        Field requestId = request.getClass().getSuperclass().getDeclaredField("id");
        requestId.setAccessible(true);
        requestId.set(request, PRACTICE_ID);

        when(practiceRepository.findById(PRACTICE_ID)).thenReturn(Optional.of(stored));
        when(practiceRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Practice updated = practiceService.updatePractice(request);

        assertSame(stored, updated);
        assertEquals(COURSE_ID, updated.getCourseId());
        assertEquals("Updated", updated.getName());
        assertEquals(ProgrammingLanguage.PYTHON, updated.getLanguage());
        assertEquals(deadline, updated.getDeadline());
        verify(practiceRepository).save(stored);
    }

    @Test
    void updateMissingPracticeThrowsNotFound() throws Exception {
        Practice request = new Practice(COURSE_ID, "Updated", true, true, ProgrammingLanguage.JAVA, new Date(), new Date());
        Field id = request.getClass().getSuperclass().getDeclaredField("id");
        id.setAccessible(true);
        id.set(request, PRACTICE_ID);
        when(practiceRepository.findById(PRACTICE_ID)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> practiceService.updatePractice(request));
        verify(practiceRepository, never()).save(any());
    }
}
