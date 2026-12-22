import http from 'k6/http';
import { check, sleep } from 'k6';

const base = __ENV.BASE_URL || '';
const lab = __ENV.LAB_ID || '';
const vus = Number(__ENV.VUS);
if (!/^http:\/\/127\.0\.0\.1:5[0-9]{4}$/.test(base) ||
    !/^[a-f0-9]{32}$/.test(lab) || ![10, 50, 100, 150, 200, 250].includes(vus)) {
  throw new Error('Use ejecutar-k6.ps1 con el laboratorio local.');
}
const scenario = 'salud_' + vus;
const url = base + '/api/health';
export const options = {
  scenarios: {
    [scenario]: { executor: 'constant-vus', vus, duration: '15s', gracefulStop: '4s' },
  },
  maxRedirects: 0,
  thresholds: {
    http_req_duration: ['p(95)<=500'],
    http_req_failed: ['rate==0'],
    checks: ['rate==1'],
    http_reqs: ['count>=' + vus],
  },
};

export default function () {
  const r = http.get(url, { timeout: '2s', redirects: 0 });
  check(r, {
    'HTTP 200': res => res.status === 200,
    'UP en laboratorio': res => res.headers['X-Lab'] === lab && res.body === '{"status":"UP"}',
  });
  sleep(1);
}

export function handleSummary(data) {
  const m = data.metrics;
  const thresholds = {};
  for (const [name, metric] of Object.entries(m)) {
    for (const [rule, result] of Object.entries(metric.thresholds || {})) {
      thresholds[name + ' ' + rule] = result.ok;
    }
  }
  const end = new Date().toISOString();
  const row = {
    end, scenario, endpoint: 'GET /api/health', vus, durationMs: data.state.testRunDurationMs,
    requests: m.http_reqs.values.count, rps: m.http_reqs.values.rate,
    avgMs: m.http_req_duration.values.avg, p95Ms: m.http_req_duration.values['p(95)'],
    errorRate: m.http_req_failed.values.rate, checkRate: m.checks.values.rate, thresholds,
  };
  const file = 'resultados/' + end.replace(/[:.]/g, '-') + '-' + scenario + '.json';
  const summary = JSON.stringify(row, null, 2) + '\n';
  return { stdout: summary, [file]: summary };
}
