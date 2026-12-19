package eu.mostserene.avogador.exerciseservice.storage;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StorageServiceImplTests {
    private static final UUID COURSE_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID TRIAL_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID EXERCISE_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID PROJECT_ID = UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final UUID SUBMISSION_ID = UUID.fromString("00000000-0000-0000-0000-000000000005");
    private static final UUID TESTCASE_ID = UUID.fromString("00000000-0000-0000-0000-000000000006");

    private static final String EXERCISE_BASE_URL =
            "http://storage/courses/" + COURSE_ID + "/trials/" + TRIAL_ID + "/exercises/" + EXERCISE_ID;

    @Test
    void exerciseResourceUrl_matchesAllProductionPaths() {
        assertEquals(EXERCISE_BASE_URL + "/template",
                StorageServiceImpl.exerciseResourceUrl(COURSE_ID, TRIAL_ID, EXERCISE_ID, "/template"));
        assertEquals(EXERCISE_BASE_URL + "/testcases/" + TESTCASE_ID,
                StorageServiceImpl.exerciseResourceUrl(COURSE_ID, TRIAL_ID, EXERCISE_ID, "/testcases/" + TESTCASE_ID));
        assertEquals(EXERCISE_BASE_URL + "/submissions/" + SUBMISSION_ID + "/strox",
                StorageServiceImpl.exerciseResourceUrl(COURSE_ID, TRIAL_ID, EXERCISE_ID, "/submissions/" + SUBMISSION_ID + "/strox"));
        assertEquals(EXERCISE_BASE_URL + "/submissions/" + SUBMISSION_ID + "/source",
                StorageServiceImpl.exerciseResourceUrl(COURSE_ID, TRIAL_ID, EXERCISE_ID, "/submissions/" + SUBMISSION_ID + "/source"));
        assertEquals(EXERCISE_BASE_URL + "/submissions/source",
                StorageServiceImpl.exerciseResourceUrl(COURSE_ID, TRIAL_ID, EXERCISE_ID, "/submissions/source"));
        assertEquals(EXERCISE_BASE_URL + "/similarity-report",
                StorageServiceImpl.exerciseResourceUrl(COURSE_ID, TRIAL_ID, EXERCISE_ID, "/similarity-report"));
    }

    @Test
    void projectSubmissionUrl_matchesProductionPath() {
        assertEquals(
                "http://storage/courses/" + COURSE_ID + "/projects/" + PROJECT_ID + "/submissions/" + SUBMISSION_ID,
                StorageServiceImpl.projectSubmissionUrl(COURSE_ID, PROJECT_ID, SUBMISSION_ID));
    }
}
