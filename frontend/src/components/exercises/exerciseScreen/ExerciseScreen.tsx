import Grid from "@mui/material/Grid";
import { CircularProgress } from "@mui/material";
import useExerciseService from "@exercises/hooks/useExerciseService.tsx";
import { useParams } from "react-router-dom";
import { useEffect, useState } from "react";
import { enqueueSnackbar } from "notistack";
import { Exercise, SubmissionResultMap, Testcase } from "@exercises/types.ts";
import ExerciseStatement from "@exercises/exerciseScreen/ExerciseStatement.tsx";
import SubmissionEditor from "@exercises/exerciseScreen/SubmissionEditor.tsx";
import SubmissionResultsPopup from "@exercises/exerciseScreen/SubmissionResultsPopup.tsx";
import { useGlobalErrorSetter } from "@error/GlobalErrorState.tsx";
import { Course } from "@courses/types.ts";

interface ExerciseScreenProps {
  exerciseId: string;
  course: Course;
}

const ExerciseScreen = ({ exerciseId, course }: ExerciseScreenProps) => {
  const {
    getExerciseById,
    getTestcasesFromExercise,
    getUserLastSubmissionFromExercise,
  } = useExerciseService();
  const globalErrorSetter = useGlobalErrorSetter();
  const { trialId } = useParams();
  const [exercise, setExercise] = useState<Exercise>();
  const [testcases, setTestcases] = useState<Testcase[]>([]);
  const [submissionResult, setSubmissionResult] =
    useState<SubmissionResultMap>();

  useEffect(() => {
    const controller = new AbortController();
    getExerciseById(exerciseId, controller.signal)
      .then((exercise) => {
        if (!controller.signal.aborted) {
          setExercise(exercise);
        }
      })
      .catch((err: Error) => {
        if (controller.signal.aborted) return;
        enqueueSnackbar(err.message, { variant: "error" });
      });

    getTestcasesFromExercise(exerciseId, controller.signal)
      .then((testcases) => {
        if (!controller.signal.aborted) {
          setTestcases(testcases);
        }
      })
      .catch((err: Error) => {
        if (controller.signal.aborted) return;
        enqueueSnackbar(err.message, { variant: "error" });
      });

    getUserLastSubmissionFromExercise(exerciseId, controller.signal)
      .then((results) => {
        if (!controller.signal.aborted) {
          setSubmissionResult(results);
        }
      })
      .catch((err: Error) => {
        if (controller.signal.aborted) return;
        enqueueSnackbar(err.message, { variant: "error" });
      });

    return () => {
      controller.abort();
      setExercise(undefined);
      setTestcases([]);
      setSubmissionResult(undefined);
    };
  }, [
    exerciseId,
    getExerciseById,
    getTestcasesFromExercise,
    getUserLastSubmissionFromExercise,
    globalErrorSetter,
  ]);

  if (trialId == null) {
    return <CircularProgress />;
  }

  return (
    <Grid container style={{ height: "100%" }}>
      <Grid item xs={5} style={{ height: "100%" }} position="relative">
        <ExerciseStatement exercise={exercise} testcases={testcases} />
        <SubmissionResultsPopup
          submissionResult={submissionResult ?? {}}
          exerciseId={exerciseId}
        />
      </Grid>
      <Grid item xs={7} style={{ height: "100%" }}>
        <SubmissionEditor
          submissionDisabled={
            submissionResult == null ||
            (Object.keys(submissionResult).length > 0 &&
              Object.values(submissionResult)[0].some(
                (result) => result.status === "PENDING",
              ))
          }
          setSubmissionResult={setSubmissionResult}
          exerciseId={exerciseId}
          trialId={trialId}
          course={course}
        />
      </Grid>
    </Grid>
  );
};

export default ExerciseScreen;
