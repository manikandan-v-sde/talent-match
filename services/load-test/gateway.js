import http from 'k6/http';
import { check, sleep } from 'k6';
import { Trend } from 'k6/metrics';

const baseUrl = __ENV.BASE_URL || 'http://localhost:8080';
const apiDuration = new Trend('gateway_api_duration');

export const options = {
  vus: 20,
  duration: '3m',
  thresholds: {
    checks: ['rate>0.99'],
    gateway_api_duration: ['p(95)<1500'],
    http_req_failed: ['rate<0.01'],
  },
};

export function setup() {
  const suffix = `${Date.now()}-${Math.floor(Math.random() * 1000000)}`;
  const registration = http.post(
    `${baseUrl}/api/auth/register`,
    JSON.stringify({
      email: `k6-${suffix}@example.com`,
      password: 'LoadTest-password123!',
      fullName: 'TalentMatch Load Test',
    }),
    { headers: { 'Content-Type': 'application/json' } },
  );
  if (registration.status < 200 || registration.status >= 300) {
    throw new Error(`Load-test registration failed with HTTP ${registration.status}.`);
  }

  const token = registration.json('accessToken');
  if (!token) {
    throw new Error('Load-test registration did not return an access token.');
  }

  const generated = http.post(
    `${baseUrl}/api/recommendations`,
    JSON.stringify({ limit: 10 }),
    {
      headers: {
        Authorization: `Bearer ${token}`,
        'Content-Type': 'application/json',
      },
    },
  );
  if (generated.status !== 200 || !Array.isArray(generated.json()) || generated.json().length === 0) {
    throw new Error(`Load-test setup could not generate recommendations (HTTP ${generated.status}).`);
  }

  return { token };
}

export default function ({ token }) {
  const endpoints = ['/api/recommendations', '/api/saved-jobs', '/api/applications'];
  const endpoint = endpoints[(__VU - 1) % endpoints.length];
  const response = http.get(`${baseUrl}${endpoint}`, {
    headers: { Authorization: `Bearer ${token}` },
  });

  const success = check(response, {
    [`${endpoint} returns HTTP 200`]: (result) => result.status === 200,
  });
  apiDuration.add(response.timings.duration);
  if (!success) {
    console.error(`${endpoint} returned HTTP ${response.status}`);
  }

  sleep(1);
}

export function handleSummary(data) {
  return {
    '/results/gateway-load-summary.json': JSON.stringify({
      root_group: data.root_group,
      metrics: data.metrics,
    }, null, 2),
  };
}
