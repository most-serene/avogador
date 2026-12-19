import {
  Button,
  Card,
  CardContent,
  Skeleton,
  Stack,
  TextField,
  Typography,
} from "@mui/material";
import { useEffect, useState } from "react";
import { useNavigate, useParams, useSearchParams } from "react-router-dom";
import useCourseService from "@courses/hooks/useCourseService";
import { UserCourseDetail } from "@courses/types";
import { enqueueSnackbar } from "notistack";
import Box from "@mui/material/Box";
import { useGlobalErrorSetter } from "@components/error/GlobalErrorState";
import { ResourceNotFoundError } from "@components/error/types";
import { AxiosError } from "axios";

const JoinCourse = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const { getCourseById, joinCourse } = useCourseService();
  const { courseId } = useParams();
  const navigate = useNavigate();
  const [course, setCourse] = useState<UserCourseDetail>();
  const [error, setError] = useState<boolean>(false);
  const globalErrorSetter = useGlobalErrorSetter();
  const [joinCode, setJoinCode] = useState<string>("");

  useEffect(() => {
    const codeFromUrl = searchParams.get("code");
    if (codeFromUrl === null) return;

    setJoinCode(codeFromUrl);
    const nextSearchParams = new URLSearchParams(searchParams);
    nextSearchParams.delete("code");
    setSearchParams(nextSearchParams, { replace: true });
  }, [searchParams, setSearchParams]);

  const joinHandler = () => {
    if (course === undefined) return;
    joinCourse(course, joinCode)
      .then((res) => {
        if (res) {
          setJoinCode("");
          enqueueSnackbar(`You joined ${course.name} successfully!`, {
            variant: "success",
          });
          navigate(`/courses/${course.id}`);
        } else {
          setError(true);
          enqueueSnackbar(`Your join code is wrong`, { variant: "error" });
        }
      })
      .catch((e: Error) => {
        console.error(e);
        enqueueSnackbar(e.message, { variant: "error" });
      });
  };

  useEffect(() => {
    if (courseId === undefined) return;

    getCourseById(courseId)
      .then((c) => {
        setCourse(c);
        if (c.role !== "EXTERNAL") {
          navigate(`/courses/${c.id}`);
        }
      })
      .catch((err) => {
        console.error(err);
        if (err instanceof AxiosError && err.response?.status === 404) {
          globalErrorSetter(
            new ResourceNotFoundError(
              { id: courseId },
              "Course",
              `Course ${courseId} not found`,
            ),
          );
        }
      });
  }, [getCourseById, courseId, globalErrorSetter, navigate]);

  return (
    <Card sx={{ width: "32rem" }} raised>
      <CardContent>
        <Stack spacing={2}>
          <Typography variant="h5" color="text.secondary" gutterBottom>
            {course ? `Join the course: ${course.name}` : <Skeleton />}
          </Typography>

          <TextField
            fullWidth
            value={joinCode}
            error={error}
            label="Join code"
            onChange={(event) => {
              setError(false);
              setJoinCode(event.target.value);
            }}
          />
        </Stack>
        <Box display="flex" justifyContent="center" marginTop=".5rem">
          <Button
            disabled={course === undefined || joinCode === ""}
            onClick={joinHandler}
            variant={"outlined"}
          >
            Join
          </Button>
        </Box>
      </CardContent>
    </Card>
  );
};

export default JoinCourse;
