import { useCallback } from "react";
import { useAvogadorApi } from "@hooks/useAvogadorApi";
import { MicroService } from "@structure/StatusPage/types";

const STATUS_REQUEST_TIMEOUT_MS = 10_000;

export const useStatusService = () => {
  const avogadorApi = useAvogadorApi();

  const getMicroservicesStatus = useCallback(
    async (signal?: AbortSignal) => {
      const { data }: { data: MicroService[] } = await avogadorApi.get(
        "/status",
        { signal, timeout: STATUS_REQUEST_TIMEOUT_MS },
      );
      return data;
    },
    [avogadorApi],
  );

  const getBackendVersion = useCallback(
    async (signal?: AbortSignal) => {
      const { data: version }: { data: string } = await avogadorApi.get("/", {
        signal,
        timeout: STATUS_REQUEST_TIMEOUT_MS,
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
