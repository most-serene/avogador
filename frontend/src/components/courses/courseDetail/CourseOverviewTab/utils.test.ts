import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { getJoinLink } from "./utils";

const getTestCourse = (
  joinCode: string | undefined = "join code",
): Parameters<typeof getJoinLink>[0] =>
  ({ id: "course-1", joinCode }) as Parameters<typeof getJoinLink>[0];

describe("getJoinLink", () => {
  beforeEach(() => {
    vi.stubGlobal("window", {
      location: { origin: "http://localhost:3000" },
    });
  });

  afterEach(() => {
    vi.unstubAllEnvs();
    vi.unstubAllGlobals();
  });

  it("uses the current origin and encodes the join code", () => {
    vi.stubEnv("VITE_REACT_BASE_URL", "");
    const joinCode = "a/b?c&d e";
    const link = getJoinLink(getTestCourse(joinCode));
    const url = new URL(link);

    expect(url.origin).toBe("http://localhost:3000");
    expect(url.pathname).toBe("/courses/course-1/join");
    expect(url.search).toBe("?code=a%2Fb%3Fc%26d+e");
    expect(url.searchParams.get("code")).toBe(joinCode);
  });

  it.each(["", "/"])(
    "builds a root link when base path is %j",
    (basePath: string) => {
      vi.stubEnv("VITE_REACT_BASE_URL", basePath);
      const url = new URL(getJoinLink(getTestCourse()));

      expect(url.pathname).toBe("/courses/course-1/join");
    },
  );

  it.each(["course-app", "/course-app", "/course-app/"])(
    "normalizes base path %j",
    (basePath: string) => {
      vi.stubEnv("VITE_REACT_BASE_URL", basePath);
      const url = new URL(getJoinLink(getTestCourse()));

      expect(url.pathname).toBe("/course-app/courses/course-1/join");
    },
  );

  it.each(["//", "///"])(
    "does not treat all-slash base path %j as protocol-relative",
    (basePath: string) => {
      vi.stubEnv("VITE_REACT_BASE_URL", basePath);
      const link = getJoinLink(getTestCourse());
      const url = new URL(link);

      expect(url.origin).toBe("http://localhost:3000");
      expect(url.pathname).toBe("/courses/course-1/join");
    },
  );
});
