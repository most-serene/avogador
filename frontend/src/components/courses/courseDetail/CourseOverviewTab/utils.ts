import { UserCourseDetail } from "@courses/types";

const getBasePath = () => {
  const configuredBase = (
    import.meta.env.VITE_REACT_BASE_URL as string | undefined
  )?.trim();
  if (
    configuredBase === undefined ||
    configuredBase === "" ||
    configuredBase === "/"
  ) {
    return "";
  }
  return `/${configuredBase.replace(/^\/+|\/+$/g, "")}`;
};

export const getJoinLink = (course: UserCourseDetail) => {
  const url = new URL(
    `${getBasePath()}/courses/${course.id}/join`,
    window.location.origin,
  );
  url.searchParams.set("code", course.joinCode ?? "");
  return url.toString();
};
