import { useCallback } from "react";
import { useAvogadorApi } from "@hooks/useAvogadorApi";
import { MicroService } from "@structure/StatusPage/types";

export const useStatusService = () => {
  const avogadorApi = useAvogadorApi();

  const getMicroservicesStatus = useCallback(
    async (signal?: AbortSignal) => {
      const { data }: { data: MicroService[] } = await avogadorApi.get(
        "/status",
        { signal },
      );
      return data;
    },
    [avogadorApi],
  );

  const getBackendVersion = useCallback(
    async (signal?: AbortSignal) => {
      const { data: version }: { data: string } = await avogadorApi.get("/", {
        signal,
      });
      return version;
    },
    [avogadorApi],
  );

  return {
    getMicroservicesStatus,
    getBackendVersion,
  };
};
