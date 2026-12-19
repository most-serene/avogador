import { useParams } from "react-router-dom";
import useTrialService from "@trials/hooks/useTrialService.tsx";
import { useEffect, useState } from "react";
import { Exam, isPractice, Practice, UserTrial } from "@trials/types.ts";
import { CourseDetail } from "@courses/types.ts";
import useCourseService from "@courses/hooks/useCourseService.tsx";
import { useGlobalErrorSetter } from "@error/GlobalErrorState.tsx";
import { ArchivedCourseError, ForbiddenError } from "@error/types.ts";
import { useAtom } from "jotai";
import userAtom from "@authentication/userAtom.ts";
import TrialDetailCollaboratorScreen from "@trials/trialDetail/TrialDetailCollaboratorScreen.tsx";
import TrialDetailStudentScreen from "@trials/trialDetail/TrialDetailStudentScreen.tsx";
import { AxiosError } from "axios";
import JoinTrialScreen from "@trials/JoinTrialScreen/JoinTrialScreen.tsx";
import { enqueueSnackbar } from "notistack";
import Box from "@mui/material/Box";
import { CircularProgress } from "@mui/material";

const TrialDetailScreen = () => {
  const { trialId } = useParams();
  const { getUserTrial, joinPractice, getTrialById } = useTrialService();
  const { getCourseById } = useCourseService();
  const [user] = useAtom(userAtom);
  const globalErrorSetter = useGlobalErrorSetter();
  const [userCourse, setUserCourse] = useState<CourseDetail>();
  const [trial, setTrial] = useState<Practice | Exam>();
  const [userTrial, setUserTrial] = useState<UserTrial | undefined | null>();

  useEffect(() => {
    if (trialId == null || !user) return;

    const controller = new AbortController();
    getTrialById(trialId, controller.signal)
      .then((trial) => {
        if (!controller.signal.aborted) {
          setTrial(trial);
        }
      })
      .catch((err: AxiosError) => {
        if (controller.signal.aborted) return;
        if (err.response && err.response.status === 403) {
          globalErrorSetter(
            new ForbiddenError(
              location.pathname,
              `${user.email} does not belong to the associated course`,
            ),
          );
        } else {
          enqueueSnackbar(err.message, { variant: "error" });
        }
      });

    return () => {
      controller.abort();
      setTrial(undefined);
    };
  }, [getTrialById, globalErrorSetter, trialId, user]);

  useEffect(() => {
    if (trial == null || !user) return;
    const controller = new AbortController();
    getCourseById(trial.courseId, controller.signal)
      .then((userCourseResponse) => {
        if (controller.signal.aborted) return;
        if (userCourseResponse.role === "EXTERNAL" && !user.isSuperuser) {
          globalErrorSetter(
            new ForbiddenError(
              location.pathname,
              `${user.email} does not belong to the associated course`,
            ),
          );
        }
        setUserCourse(userCourseResponse);
      })
      .catch((err: Error) => {
        if (controller.signal.aborted) return;
        if (err instanceof AxiosError && err.response?.status === 410) {
          globalErrorSetter(new ArchivedCourseError(err.message));
        } else {
          enqueueSnackbar(err.message, { variant: "error" });
        }
      });

    getUserTrial(user, trial, controller.signal)
      .then((userTrialResponse) => {
        if (!controller.signal.aborted) {
          setUserTrial(userTrialResponse);
        }
      })
      .catch((err: Error) => {
        if (controller.signal.aborted) return;
        if (err instanceof AxiosError && err.response?.status === 404) {
          setUserTrial(null);
        } else {
          enqueueSnackbar(err.message, { variant: "error" });
        }
      });

    return () => {
      controller.abort();
      setUserCourse(undefined);
      setUserTrial(undefined);
    };
  }, [getCourseById, getUserTrial, globalErrorSetter, trial, user]);

  if (
    !trial ||
    !user ||
    !userCourse ||
    userTrial === undefined ||
    (userCourse.role === "EXTERNAL" && !user.isSuperuser)
  ) {
    return (
      <Box
        style={{
          display: "flex",
          height: "100%",
        }}
        justifyContent={"center"}
        alignItems={"center"}
      >
        <CircularProgress size={80} />
      </Box>
    );
  }

  if (userCourse.role === "STUDENT" && !user.isSuperuser) {
    if (userTrial?.startTime !== undefined) {
      return <TrialDetailStudentScreen trial={trial} course={userCourse} />;
    }
    return (
      <JoinTrialScreen
        trial={trial}
        joinHandler={() => {
          if (isPractice(trial)) {
            joinPractice(trial.id)
              .then((ut) => {
                setUserTrial(ut);
              })
              .catch((err: Error) => {
                console.error(err);
                enqueueSnackbar(err.message, { variant: "error" });
              });
          }
        }}
      />
    );
  }

  return <TrialDetailCollaboratorScreen trial={trial} course={userCourse} />;
};

export default TrialDetailScreen;
