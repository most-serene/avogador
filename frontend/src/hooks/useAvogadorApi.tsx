import axios, { AxiosError, isCancel } from "axios";
import { atom, getDefaultStore, useAtom } from "jotai";
import { globalErrorAtom } from "@components/error/GlobalErrorState";
import userAtom from "@authentication/userAtom.ts";

const DEFAULT_TIMEOUT_MS = 30_000;
export const FILE_TRANSFER_TIMEOUT_MS = 10 * 60_000;
const MAX_GET_RETRIES = 2;
const RETRY_BASE_DELAY_MS = 300;

type RetryableRequestConfig = NonNullable<AxiosError["config"]> & {
  _retryCount?: number;
};

const wait = (milliseconds: number) =>
  new Promise((resolve) => setTimeout(resolve, milliseconds));

const avogadorApiClient = axios.create({
  baseURL: `${import.meta.env.VITE_AVOGADOR_BACKEND_API_ADDRESS}`,
  withCredentials: true,
  timeout: DEFAULT_TIMEOUT_MS,
});

const getStoredCSRF = (): string | null => {
  try {
    return typeof localStorage === "undefined"
      ? null
      : localStorage.getItem("Jwt-CSRF-Hash");
  } catch {
    return null;
  }
};

const storedCSRF = getStoredCSRF();
if (storedCSRF !== null) {
  avogadorApiClient.defaults.headers.common["Jwt-CSRF-Hash"] = storedCSRF;
}

avogadorApiClient.interceptors.response.use(
  (response) => {
    if (response.data instanceof Object) {
      handleDates(response.data);
    }
    return response;
  },
  async (error: AxiosError) => {
    const config = error.config as RetryableRequestConfig | undefined;
    if (config === undefined) {
      throw error;
    }
    const status = error.response?.status;
    const isCanceled = isCancel(error) || error.code === "ERR_CANCELED";
    const isTimeout =
      error.code === "ECONNABORTED" || error.code === "ETIMEDOUT";
    const isIdempotentGet = config.method?.toLowerCase() === "get";
    const isRetryable =
      isIdempotentGet &&
      !isCanceled &&
      !isTimeout &&
      (error.response == null || status === 429 || (status ?? 0) >= 500);

    if (isRetryable) {
      const retryCount = config._retryCount ?? 0;
      if (retryCount < MAX_GET_RETRIES) {
        config._retryCount = retryCount + 1;
        await wait(RETRY_BASE_DELAY_MS * 2 ** retryCount);
        if (config.signal?.aborted === true) {
          throw error;
        }
        return avogadorApiClient.request(config);
      }
    }

    if (status != null && status >= 500) {
      getDefaultStore().set(globalErrorAtom, error);
    } else if (status === 401) {
      getDefaultStore().set(userAtom, null);
    }
    throw error;
  },
);

const avogadorApiClientAtom = atom(() => avogadorApiClient);

export const useAvogadorApi = () => {
  const [avogadorApi] = useAtom(avogadorApiClientAtom);
  return avogadorApi;
};

/*
const isoDateFormat = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2}(?:\.\d*)?)((-(\d{2}):(\d{2})|Z)?)$/;

function isIsoDateString(value: any): boolean {
  return value && typeof value === "string" && isoDateFormat.test(value);
}
*/

const dateFields = [
  "creationTimestamp",
  "expirationTimestamp",
  "deadline",
  "expiration",
  "joinDate",
  "startTimestamp",
  "startTime",
  "finishTime",
  "timestamp",
  "executionDate",
];

/* eslint-disable */
const handleDates = (body: any) => {
  if (body == null) return body;
  for (const key of Object.keys(body)) {
    const value = body[key];
    if (
      typeof value !== "number" &&
      dateFields.includes(key) &&
      !isNaN(Date.parse(value))
    ) {
      body[key] = new Date(value);
    } else if (typeof value === "object") handleDates(value);
  }
};
/* eslint-enable */
