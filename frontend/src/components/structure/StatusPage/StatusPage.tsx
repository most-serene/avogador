import { useEffect, useState } from "react";
import MicroServiceStatus from "@structure/StatusPage/MicroServiceStatus/MicroServiceStatus";
import { useStatusService } from "@structure/StatusPage/hooks/useStatusService";
import { MicroService } from "@structure/StatusPage/types";
import {
  Button,
  Card,
  CardContent,
  CircularProgress,
  Grid,
  Stack,
  Typography,
} from "@mui/material";

const POLL_INTERVAL_MS = 15_000;
const MAX_BACKOFF_MS = 60_000;

const StatusPage = () => {
  const { getMicroservicesStatus, getBackendVersion } = useStatusService();
  const [microServices, setMicroServices] = useState<MicroService[]>();
  const [gatewayError, setGatewayError] = useState<boolean>(false);
  const [version, setVersion] = useState<string>();
  const [versionError, setVersionError] = useState<boolean>(false);
  const [refreshToken, setRefreshToken] = useState(0);

  useEffect(() => {
    let timer: ReturnType<typeof setTimeout> | undefined;
    let controller: AbortController | undefined;
    let consecutiveFailures = 0;

    const poll = async () => {
      const currentController = new AbortController();
      controller = currentController;

      const [versionResult, servicesResult] = await Promise.allSettled([
        getBackendVersion(currentController.signal),
        getMicroservicesStatus(currentController.signal),
      ]);

      if (currentController.signal.aborted) return;

      if (versionResult.status === "fulfilled") {
        setVersion(versionResult.value);
        setVersionError(false);
      } else {
        setVersionError(true);
      }
      if (servicesResult.status === "fulfilled") {
        setMicroServices(servicesResult.value);
        setGatewayError(false);
        consecutiveFailures = 0;
      } else {
        setGatewayError(true);
        consecutiveFailures += 1;
      }

      const delay = Math.min(
        POLL_INTERVAL_MS * 2 ** Math.max(consecutiveFailures - 1, 0),
        MAX_BACKOFF_MS,
      );
      timer = setTimeout(() => {
        void poll();
      }, delay);
    };

    void poll();

    return () => {
      controller?.abort();
      if (timer !== undefined) {
        clearTimeout(timer);
      }
    };
  }, [getMicroservicesStatus, getBackendVersion, refreshToken]);

  const GatewayAddressCard = () => {
    return (
      <>
        <Card sx={{ width: "32rem" }} raised>
          <CardContent>
            <Typography variant="h5">API gateway address:</Typography>
            <Typography variant="body1" textAlign={"center"}>
              {versionError ? "Unknown (version request failed)" : version}
            </Typography>
          </CardContent>
        </Card>
      </>
    );
  };

  const isInitialLoading = microServices === undefined && !gatewayError;

  if (isInitialLoading) {
    return (
      <>
        <Grid container style={{ marginTop: "2rem" }}>
          <Grid
            item
            xs={12}
            display="flex"
            justifyContent="center"
            alignItems="center"
          >
            <Stack spacing={2}>
              <GatewayAddressCard />
              <Card sx={{ width: "32rem" }} raised>
                <CardContent>
                  <Typography variant="h5">Services status:</Typography>
                  <Grid container justifyContent="center" alignContent="center">
                    <CircularProgress color="primary" />
                  </Grid>
                </CardContent>
              </Card>
            </Stack>
          </Grid>
        </Grid>
      </>
    );
  }

  return (
    <>
      <Grid container style={{ marginTop: "2rem" }}>
        <Grid
          item
          xs={12}
          display="flex"
          justifyContent="center"
          alignItems="center"
        >
          <Stack spacing={2}>
            <GatewayAddressCard />
            <Card sx={{ width: "32rem" }} raised>
              <CardContent>
                <Typography variant="h5" marginBottom={1}>
                  Services status:
                </Typography>
                {gatewayError ? (
                  <>
                    <Typography variant="body1">
                      The gateway is offline
                    </Typography>
                    <Button
                      sx={{ mt: 1 }}
                      variant="outlined"
                      onClick={() => {
                        setRefreshToken((token) => token + 1);
                      }}
                    >
                      Retry now
                    </Button>
                  </>
                ) : (
                  <>
                    <Stack spacing={1}>
                      {(microServices ?? []).map((service) => (
                        <MicroServiceStatus
                          key={service.name}
                          service={service}
                        />
                      ))}
                    </Stack>
                    <Button
                      sx={{ mt: 1 }}
                      variant="outlined"
                      onClick={() => {
                        setRefreshToken((token) => token + 1);
                      }}
                    >
                      Refresh
                    </Button>
                  </>
                )}
              </CardContent>
            </Card>
          </Stack>
        </Grid>
      </Grid>
    </>
  );
};

export default StatusPage;
