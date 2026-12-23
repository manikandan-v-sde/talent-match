import http from 'k6/http';
import { check } from 'k6';

const baseUrl = __ENV.BASE_URL || 'http://localhost:8080';

export const options = {
  vus: 1,
  iterations: 1,
  batch: 100,
  batchPerHost: 100,
  thresholds: {
    checks: ['rate>0.95'],
  },
};

export function setup() {
  const registration = http.post(
    `${baseUrl}/api/auth/register`,
    JSON.stringify({
      email: `k6-limit-${Date.now()}@example.com`,
      password: 'LoadTest-password123!',
      fullName: 'TalentMatch Rate Limit Test',
    }),
    { headers: { 'Content-Type': 'application/json' } },
  );
  if (registration.status < 200 || registration.status >= 300) {
    throw new Error(`Rate-limit setup failed with HTTP ${registration.status}.`);
  }

  const token = registration.json('accessToken');
  if (!token) {
    throw new Error('Rate-limit setup did not receive an access token.');
  }
  return { token };
}

export default function ({ token }) {
  const requests = Array.from({ length: 100 }, () => [
    'GET',
    `${baseUrl}/api/recommendations`,
    null,
    { headers: { Authorization: `Bearer ${token}` } },
  ]);
  const responses = http.batch(requests);
  const statuses = responses.map((response) => response.status);

  check(statuses, {
    'the burst allows traffic within capacity': (values) => values.some((status) => status === 200),
    'the burst rejects requests beyond capacity': (values) => values.some((status) => status === 429),
  });
}

export function handleSummary(data) {
  return {
    '/results/rate-limit.json': JSON.stringify({
      root_group: data.root_group,
      metrics: data.metrics,
    }, null, 2),
  };
}
