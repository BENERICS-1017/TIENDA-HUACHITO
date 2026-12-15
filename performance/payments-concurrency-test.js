
import http from 'k6/http';
import { check } from 'k6';
import exec from 'k6/execution';

const TOKEN = __ENV.ACCESS_TOKEN;
const BASE_URL = 'http://127.0.0.1:8089';
const CUSTOMER_ID = '33333333-3333-4333-8333-333333333333';

if (!TOKEN) {
  throw new Error('Falta la variable ACCESS_TOKEN');
}

export const options = {
  scenarios: {
    pagos_simultaneos: {
      executor: 'per-vu-iterations',
      vus: 2,
      iterations: 1,
      maxDuration: '15s',
    },
  },
  thresholds: {
    http_req_duration: ['max<=3000'],
    http_req_failed: ['rate==0'],
    checks: ['rate==1'],
  },
};

export default function () {
  const vu = exec.vu.idInTest;

  const operationId =
    vu === 1
      ? '44444444-4444-4444-8444-444444444441'
      : '44444444-4444-4444-8444-444444444442';

  const payload = JSON.stringify({
    operationId,
    customerId: CUSTOMER_ID,
    amount: 30.00,
    method: 'CASH',
  });

  const response = http.post(
    `${BASE_URL}/credit/payment/insert`,
    payload,
    {
      headers: {
        Authorization: `Bearer ${TOKEN}`,
        'Content-Type': 'application/json',
      },
      tags: { name: 'pago_concurrente' },
    }
  );

  check(response, {
    'HTTP 200': (r) => r.status === 200,
    'Pago registrado': (r) =>
      r.status === 200 && r.json('type') === 'success',
    'Respuesta menor a 3 segundos': (r) =>
      r.timings.duration <= 3000,
  });

  console.log(
    `Usuario ${vu}: HTTP ${response.status}, ` +
    `duración ${response.timings.duration.toFixed(2)} ms`
  );
}
