
import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = 'http://127.0.0.1:8088';
const TOKEN = __ENV.ACCESS_TOKEN;

if (!TOKEN) {
  throw new Error('Falta la variable ACCESS_TOKEN');
}

export const options = {
  stages: [
    { duration: '10s', target: 100 },
    { duration: '10s', target: 200 },
    { duration: '10s', target: 300 },
    { duration: '10s', target: 400 },
    { duration: '10s', target: 500 },
    { duration: '30s', target: 500 },
    { duration: '10s', target: 0 },
  ],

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
    `${BASE_URL}/api/product/search?page=0&size=10`,
    {
      headers: {
        Authorization: `Bearer ${TOKEN}`,
        Accept: 'application/json',
      },
    }
  );

  check(response, {
    'HTTP 200': (r) => r.status === 200,
    'Respuesta exitosa': (r) =>
      r.status === 200 && r.json('type') === 'success',
  });

  sleep(1);
}
