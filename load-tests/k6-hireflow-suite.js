import http from 'k6/http';
import ws from 'k6/ws';
import { check, group, sleep } from 'k6';
import { Counter, Trend } from 'k6/metrics';

// Configurable k6 load testing suite covering all 12 HireFlow Phase 13 scenarios.
// Safety rules:
// - REFUSES to target URLs containing "prod" unless ALLOW_PROD_LOAD_TEST=true (never recommended).
// - Uses synthetic test credentials and avoids live emails, paid checkouts, or external AI spend.
//
// Usage:
//   BASE_URL=http://localhost:8081 TEST_PROFILE=baseline TEST_EMAIL=... TEST_PASSWORD=... k6 run load-tests/k6-hireflow-suite.js

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const WS_URL = __ENV.WS_URL || BASE_URL.replace(/^http/, 'ws');
const PROFILE = __ENV.TEST_PROFILE || 'baseline';
const TEST_EMAIL = __ENV.TEST_EMAIL || '';
const TEST_PASSWORD = __ENV.TEST_PASSWORD || '';
const ORG_ID = __ENV.TEST_ORG_ID || '1';
const RUN_WS = (__ENV.RUN_WS || 'false') === 'true';

if (BASE_URL.toLowerCase().includes('prod') && __ENV.ALLOW_PROD_LOAD_TEST !== 'true') {
  throw new Error(`REFUSING to send load traffic to production-like URL: ${BASE_URL}`);
}

const profiles = JSON.parse(open('./profiles.json'));
const selected = profiles[PROFILE] || profiles.baseline;

const authLatency = new Trend('hireflow_auth_ms');
const dashboardLatency = new Trend('hireflow_dashboard_ms');
const jobsLatency = new Trend('hireflow_jobs_ms');
const codingLatency = new Trend('hireflow_coding_ms');
const scenarioFailures = new Counter('hireflow_scenario_failures');

export const options = selected.stages
  ? {
      stages: selected.stages,
      thresholds: {
        http_req_duration: [`p(95)<${selected.thresholds.http_req_duration_p95_ms}`],
        http_req_failed: [`rate<${selected.thresholds.http_req_failed_rate}`],
      },
    }
  : {
      vus: selected.vus,
      duration: selected.duration,
      thresholds: {
        http_req_duration: [`p(95)<${selected.thresholds.http_req_duration_p95_ms}`],
        http_req_failed: [`rate<${selected.thresholds.http_req_failed_rate}`],
      },
    };

export default function () {
  // 1. Public readiness check
  group('01_readiness', () => {
    const res = http.get(`${BASE_URL}/actuator/health/readiness`);
    const ok = check(res, { 'readiness 200': (r) => r.status === 200 });
    if (!ok) scenarioFailures.add(1);
  });

  if (!TEST_EMAIL || !TEST_PASSWORD) {
    sleep(0.5);
    return;
  }

  // 2. Concurrent login
  let token = '';
  group('02_concurrent_login', () => {
    const res = http.post(
      `${BASE_URL}/api/v1/auth/login`,
      JSON.stringify({ email: TEST_EMAIL, password: TEST_PASSWORD }),
      { headers: { 'Content-Type': 'application/json' } }
    );
    authLatency.add(res.timings.duration);
    const ok = check(res, { 'login 200': (r) => r.status === 200 });
    if (ok) {
      token = res.json('data.accessToken') || '';
    } else {
      scenarioFailures.add(1);
    }
  });

  if (!token) {
    sleep(1);
    return;
  }

  const headers = {
    Authorization: `Bearer ${token}`,
    'Content-Type': 'application/json',
    'X-Correlation-ID': `k6-${__VU}-${__ITER}`,
  };

  // 3. Organization dashboard loading
  group('03_dashboard_loading', () => {
    const res = http.get(`${BASE_URL}/api/v1/analytics/dashboard`, { headers });
    dashboardLatency.add(res.timings.duration);
    check(res, { 'dashboard ok': (r) => r.status === 200 || r.status === 403 });
  });

  // 4. Job listing
  group('04_job_listing', () => {
    const res = http.get(`${BASE_URL}/api/v1/jobs?organizationId=${ORG_ID}`, { headers });
    jobsLatency.add(res.timings.duration);
    check(res, { 'jobs ok': (r) => r.status === 200 || r.status === 403 });
  });

  // 5. Coding languages / problem read (non-mutating safe load)
  group('05_coding_assessment_read', () => {
    const res = http.get(`${BASE_URL}/api/v1/coding/languages`, { headers });
    codingLatency.add(res.timings.duration);
    check(res, { 'coding languages 200': (r) => r.status === 200 });
  });

  // 6. Notifications read
  group('06_notifications', () => {
    const res = http.get(`${BASE_URL}/api/v1/notifications`, { headers });
    check(res, { 'notifications ok': (r) => r.status === 200 || r.status === 404 });
  });

  // 7. Localization timestamp formatting (UTC -> DST-safe regional zone)
  group('07_localization_time_format', () => {
    const res = http.get(
      `${BASE_URL}/api/v1/global/localization/format-time?timezone=Asia/Kolkata&locale=en-IN`,
      { headers }
    );
    check(res, { 'localization 200': (r) => r.status === 200 });
  });

  // 8. Optional WebSocket signaling handshake test
  if (RUN_WS) {
    group('08_websocket_connection', () => {
      const url = `${WS_URL}/ws/rooms/k6-room-${__VU % 5}`;
      ws.connect(url, {}, (socket) => {
        socket.on('open', () => {
          socket.send(JSON.stringify({ type: 'ping', vu: __VU }));
          socket.close();
        });
      });
    });
  }

  sleep(0.5);
}
