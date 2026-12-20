package eu.mostserene.avogador.exerciseservice.testcases;

import eu.mostserene.avogador.exerciseservice.exercises.codingexercises.CodingExercise;
import eu.mostserene.avogador.exerciseservice.storage.StorageService;
import eu.mostserene.avogador.exerciseservice.submissionresults.SubmissionResultService;
import eu.mostserene.avogador.exerciseservice.utils.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TestcaseServiceImplTests {
    private static final UUID EXERCISE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OTHER_EXERCISE_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID TESTCASE_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");

    private TestcaseRepository repository;
    private SubmissionResultService submissionResultService;
    private StorageService storageService;
    private TestcaseServiceImpl testcaseService;
    private CodingExercise exercise;

    @BeforeEach
    void setup() {
        repository = mock(TestcaseRepository.class);
        submissionResultService = mock(SubmissionResultService.class);
        storageService = mock(StorageService.class);
        testcaseService = new TestcaseServiceImpl();
        ReflectionTestUtils.setField(testcaseService, "repository", repository);
        ReflectionTestUtils.setField(testcaseService, "submissionResultService", submissionResultService);
        ReflectionTestUtils.setField(testcaseService, "storageService", storageService);

        exercise = mock(CodingExercise.class);
        when(exercise.getId()).thenReturn(EXERCISE_ID);
    }

    @Test
    void getTestcaseForForeignExerciseReturnsEmptyWithoutStorageAccess() {
        Testcase foreignTestcase = testcaseOwnedBy(OTHER_EXERCISE_ID);
        when(repository.findById(TESTCASE_ID)).thenReturn(Optional.of(foreignTestcase));

        assertTrue(testcaseService.getTestcase(exercise, TESTCASE_ID).isEmpty());
        verify(storageService, never()).getTestcase(any(), any());
    }

    @Test
    void getTestcaseForMissingTestcaseReturnsEmpty() {
        when(repository.findById(TESTCASE_ID)).thenReturn(Optional.empty());

        assertTrue(testcaseService.getTestcase(exercise, TESTCASE_ID).isEmpty());
        verify(storageService, never()).getTestcase(any(), any());
    }

    @Test
    void getTestcaseForOwnedExerciseReturnsDetailFromStorage() {
        Testcase ownedTestcase = testcaseOwnedBy(EXERCISE_ID);
        TestcaseDetailDto expected = new TestcaseDetailDto(TESTCASE_ID, EXERCISE_ID, true, 0, "in", "out");
        when(repository.findById(TESTCASE_ID)).thenReturn(Optional.of(ownedTestcase));
        when(storageService.getTestcase(exercise, TESTCASE_ID))
                .thenReturn(Optional.of(new TestcaseIODto(TESTCASE_ID, "in", "out")));
        when(ownedTestcase.toDetailDto("in", "out")).thenReturn(expected);

        Optional<TestcaseDetailDto> result = testcaseService.getTestcase(exercise, TESTCASE_ID);

        assertTrue(result.isPresent());
        assertEquals(expected, result.get());
    }

    @Test
    void deleteTestcaseForForeignExerciseThrowsNotFoundWithoutDeletingResults() {
        Testcase foreignTestcase = testcaseOwnedBy(OTHER_EXERCISE_ID);
        when(repository.findById(TESTCASE_ID)).thenReturn(Optional.of(foreignTestcase));

        assertThrows(NotFoundException.class, () -> testcaseService.deleteTestcase(exercise, TESTCASE_ID));
        verify(submissionResultService, never()).deleteSubmissionResultsByTestcaseId(any());
        verify(repository, never()).deleteById(any());
        verify(storageService, never()).deleteTestcase(any(), any());
    }

    @Test
    void deleteTestcaseForMissingTestcaseThrowsNotFoundWithoutDeletingResults() {
        when(repository.findById(TESTCASE_ID)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> testcaseService.deleteTestcase(exercise, TESTCASE_ID));
        verify(submissionResultService, never()).deleteSubmissionResultsByTestcaseId(any());
        verify(repository, never()).deleteById(any());
        verify(storageService, never()).deleteTestcase(any(), any());
    }

    @Test
    void deleteTestcaseForOwnedExerciseDeletesResultsEntityAndStorage() {
        Testcase ownedTestcase = testcaseOwnedBy(EXERCISE_ID);
        when(repository.findById(TESTCASE_ID)).thenReturn(Optional.of(ownedTestcase));

        testcaseService.deleteTestcase(exercise, TESTCASE_ID);

        verify(submissionResultService).deleteSubmissionResultsByTestcaseId(TESTCASE_ID);
        verify(repository).deleteById(TESTCASE_ID);
        verify(storageService).deleteTestcase(exercise, TESTCASE_ID);
    }

    private Testcase testcaseOwnedBy(UUID exerciseId) {
        CodingExercise owner = mock(CodingExercise.class);
        when(owner.getId()).thenReturn(exerciseId);
        Testcase testcase = mock(Testcase.class);
        when(testcase.getId()).thenReturn(TESTCASE_ID);
        when(testcase.getExercise()).thenReturn(owner);
        return testcase;
    }
}
