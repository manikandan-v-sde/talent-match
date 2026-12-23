import http from 'k6/http';
import { check, sleep } from 'k6';

const baseUrl = __ENV.BASE_URL || 'http://api-gateway:8080';
const prometheusUrl = 'http://prometheus:9090';
const jaegerUrl = 'http://jaeger:16686';
const expectedTargets = 5;

export const options = {
  vus: 1,
  iterations: 1,
  thresholds: {
    checks: ['rate>0.99'],
  },
};

function waitForPrometheusTargets() {
  const deadline = Date.now() + 90000;
  const query = encodeURIComponent('up{job="talentmatch"}');

  while (Date.now() < deadline) {
    const response = http.get(`${prometheusUrl}/api/v1/query?query=${query}`, { timeout: '5s' });
    if (response.status === 200) {
      const results = response.json('data.result');
      if (Array.isArray(results)
        && results.length === expectedTargets
        && results.every((result) => result.value[1] === '1')) {
        return results.length;
      }
    }
    sleep(2);
  }

  throw new Error('Prometheus did not report all five service targets as up within 90 seconds.');
}

function registerTraceRequest() {
  const suffix = `${Date.now()}-${Math.floor(Math.random() * 1000000)}`;
  const response = http.post(
    `${baseUrl}/api/auth/register`,
    JSON.stringify({
      email: `observability-${suffix}@example.com`,
      password: 'ObservabilityTest-password123!',
      fullName: 'TalentMatch Observability Test',
    }),
    { headers: { 'Content-Type': 'application/json' } },
  );
  if (response.status < 200 || response.status >= 300) {
    throw new Error(`Trace-generating registration failed with HTTP ${response.status}.`);
  }
}

function traceHasGatewayAndAuthSpans(response) {
  if (response.status !== 200) {
    return false;
  }

  const traces = response.json('data');
  if (!Array.isArray(traces)) {
    return false;
  }

  return traces.some((trace) => {
    const services = Object.values(trace.processes || {}).map((process) => process.serviceName);
    return services.includes('api-gateway') && services.includes('auth-service');
  });
}

function waitForGatewayTrace() {
  const deadline = Date.now() + 30000;
  let serviceStatus = 0;
  let serviceNames = [];
  let traceStatus = 0;
  let traceCount = 0;
  let traceServiceNames = [];

  while (Date.now() < deadline) {
    const servicesResponse = http.get(`${jaegerUrl}/api/services`, { timeout: '5s' });
    serviceStatus = servicesResponse.status;
    if (serviceStatus === 200) {
      const services = servicesResponse.json('data');
      serviceNames = Array.isArray(services) ? services : [];
    }

    const response = http.get(
      `${jaegerUrl}/api/traces?service=api-gateway&lookback=1h&limit=20`,
      { timeout: '5s' },
    );
    traceStatus = response.status;
    traceServiceNames = [];
    if (traceStatus === 200) {
      const traces = response.json('data');
      traceCount = Array.isArray(traces) ? traces.length : 0;
      if (Array.isArray(traces)) {
        traceServiceNames = traces.flatMap((trace) => Object.values(trace.processes || {})
          .map((process) => process.serviceName));
      }
    }
    if (traceHasGatewayAndAuthSpans(response)) {
      return true;
    }
    sleep(2);
  }

  throw new Error(
    `Jaeger trace missing: servicesStatus=${serviceStatus}, services=${serviceNames.join(',')}, `
    + `traceStatus=${traceStatus}, traces=${traceCount}, spans=${traceServiceNames.join(',')}.`,
  );
}

export function setup() {
  const targetCount = waitForPrometheusTargets();
  registerTraceRequest();
  sleep(3);

  return {
    targetCount,
    gatewayTraceVisible: waitForGatewayTrace(),
  };
}

export default function (data) {
  check(data, {
    'Prometheus reports all five services up': (result) => result.targetCount === expectedTargets,
    'Jaeger shows gateway and auth-service spans': (result) => result.gatewayTraceVisible,
  });
}

export function handleSummary(data) {
  return {
    '/results/observability-summary.json': JSON.stringify({
      root_group: data.root_group,
      metrics: data.metrics,
    }, null, 2),
  };
}
