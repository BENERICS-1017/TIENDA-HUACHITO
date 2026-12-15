
import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  vus: 10,
  duration: '30s',

  thresholds: {
    http_req_duration: [
      'p(95)<=3000',
      'max<=3000',
    ],
    http_req_failed: ['rate==0'],
    checks: ['rate==1'],
  },
};

export default function () {
  const response = http.get(
    'http://127.0.0.1:8088/api/health'
  );

  check(response, {
    'HTTP 200': (r) => r.status === 200,
    'Backend UP': (r) =>
      r.json('status') === 'UP',
  });

  sleep(1);
}
