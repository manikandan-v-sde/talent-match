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

function waitForGatewayTrace() {
  const deadline = Date.now() + 30000;
  let serviceStatus = 0;
  let serviceNames = [];
  let traceStatus = 0;
  let traceError = '';
  let traceCount = 0;
  let traceServiceNames = [];
  let sharedTraceCount = 0;

  while (Date.now() < deadline) {
    const servicesResponse = http.get(`${jaegerUrl}/api/v3/services`, { timeout: '5s' });
    serviceStatus = servicesResponse.status;
    if (serviceStatus === 200) {
      const services = servicesResponse.json('services');
      serviceNames = Array.isArray(services) ? services : [];
    }

    const startTimeMin = new Date(Date.now() - 60 * 60 * 1000).toISOString();
    const startTimeMax = new Date(Date.now() + 1000).toISOString();
    const response = http.post(
      `${jaegerUrl}/api/v3/traces`,
      JSON.stringify({
        query: {
          serviceName: 'api-gateway',
          startTimeMin,
          startTimeMax,
          pagination: { pageSize: 20 },
        },
      }),
      { headers: { 'Content-Type': 'application/json' }, timeout: '5s' },
    );
    traceStatus = response.status;
    traceError = '';
    if (traceStatus >= 400) {
      const errorBody = response.json();
      traceError = (errorBody && errorBody.error && errorBody.error.message)
        || (errorBody && errorBody.message)
        || `HTTP ${traceStatus}`;
    }
    sharedTraceCount = 0;
    traceServiceNames = [];
    if (traceStatus === 200) {
      const traceData = response.json('result');
      const resourceSpans = traceData && traceData.resourceSpans;
      traceCount = Array.isArray(resourceSpans) ? resourceSpans.length : 0;
      const traceIdsByService = {};
      if (Array.isArray(resourceSpans)) {
        for (const resourceSpan of resourceSpans) {
          const attributes = resourceSpan.resource && resourceSpan.resource.attributes;
          const serviceAttribute = Array.isArray(attributes)
            ? attributes.find((attribute) => attribute.key === 'service.name')
            : null;
          const serviceName = serviceAttribute
            && serviceAttribute.value
            && serviceAttribute.value.stringValue;
          if (!serviceName) {
            continue;
          }

          traceServiceNames.push(serviceName);
          traceIdsByService[serviceName] = traceIdsByService[serviceName] || [];
          for (const scopeSpan of resourceSpan.scopeSpans || []) {
            for (const span of scopeSpan.spans || []) {
              if (span.traceId) {
                traceIdsByService[serviceName].push(span.traceId);
              }
            }
          }
        }
      }
      const gatewayTraceIds = traceIdsByService['api-gateway'] || [];
      const authTraceIds = new Set(traceIdsByService['auth-service'] || []);
      sharedTraceCount = gatewayTraceIds.filter((traceId) => authTraceIds.has(traceId)).length;
    }
    if (sharedTraceCount > 0) {
      return true;
    }
    if (traceStatus >= 400 && traceStatus < 500) {
      break;
    }
    sleep(2);
  }

  throw new Error(
    `Jaeger trace missing: servicesStatus=${serviceStatus}, services=${serviceNames.join(',')}, `
    + `traceStatus=${traceStatus}, traceError=${traceError}, resourceSpans=${traceCount}, `
    + `servicesWithSpans=${traceServiceNames.join(',')}, sharedTraces=${sharedTraceCount}.`,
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
