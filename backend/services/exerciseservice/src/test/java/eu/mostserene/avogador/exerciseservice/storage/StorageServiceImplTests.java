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

    @Test
    void exerciseResourceUrl_hasNoSpacesInPath() {
        assertEquals(
                "http://storage/courses/" + COURSE_ID + "/trials/" + TRIAL_ID + "/exercises/" + EXERCISE_ID + "/template",
                StorageServiceImpl.exerciseResourceUrl(COURSE_ID, TRIAL_ID, EXERCISE_ID, "/template"));
        assertEquals(
                "http://storage/courses/" + COURSE_ID + "/trials/" + TRIAL_ID + "/exercises/" + EXERCISE_ID + "/submissions/" + SUBMISSION_ID + "/strox",
                StorageServiceImpl.exerciseResourceUrl(COURSE_ID, TRIAL_ID, EXERCISE_ID, "/submissions/" + SUBMISSION_ID + "/strox"));
    }

    @Test
    void projectSubmissionUrl_hasNoSpacesInPath() {
        assertEquals(
                "http://storage/courses/" + COURSE_ID + "/projects/" + PROJECT_ID + "/submissions/" + SUBMISSION_ID,
                StorageServiceImpl.projectSubmissionUrl(COURSE_ID, PROJECT_ID, SUBMISSION_ID));
    }
}
