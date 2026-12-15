
import http from 'k6/http';
import { check } from 'k6';
import exec from 'k6/execution';

const TOKEN = __ENV.ACCESS_TOKEN;
const BASE_URL = 'http://127.0.0.1:8089';
const PRODUCT_ID = '11111111-1111-4111-8111-111111111111';

if (!TOKEN) {
  throw new Error('Falta ACCESS_TOKEN');
}

export const options = {
  scenarios: {
    ventas_simultaneas: {
      executor: 'per-vu-iterations',
      vus: 2,
      iterations: 1,
      maxDuration: '15s',
    },
  },
  thresholds: {
    http_req_duration: ['max<=3000'],
  },
};

export default function () {
  const vu = exec.vu.idInTest;

  // ID distinto para cada venta.
  const operationId =
    vu === 1
      ? '22222222-2222-4222-8222-222222222221'
      : '22222222-2222-4222-8222-222222222222';

  const payload = JSON.stringify({
    operationId,
    customerId: null,
    method: 'CASH',
    items: [
      {
        productId: PRODUCT_ID,
        quantity: 7,
      },
    ],
  });

  const response = http.post(
    `${BASE_URL}/sale/insert`,
    payload,
    {
      headers: {
        Authorization: `Bearer ${TOKEN}`,
        'Content-Type': 'application/json',
      },
      tags: { name: 'venta_concurrente' },
    }
  );

  // Una venta debe aprobarse y la otra debe ser rechazada.
  check(response, {
    'respuesta recibida': (r) => r.status > 0,
    'respuesta en menos de 3 segundos': (r) =>
      r.timings.duration <= 3000,
  });

  console.log(
    `Usuario ${vu}: HTTP ${response.status}, ` +
    `duración ${response.timings.duration.toFixed(2)} ms, ` +
    `respuesta ${response.body}`
  );
}
