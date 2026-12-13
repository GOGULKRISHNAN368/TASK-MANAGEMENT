import http from "k6/http";
import { check, sleep } from "k6";

const BASE_URL = __ENV.BASE_URL || "http://localhost:8080";

export const options = {
  vus: 1,
  duration: "20s",
  thresholds: {
    http_req_failed: ["rate<0.01"],
    http_req_duration: ["p(95)<500"]
  }
};

export function setup() {
  const csrfRes = http.get(`${BASE_URL}/api/auth/csrf`);
  const token = csrfRes.json("token");
  const email = `k6-smoke-${Date.now()}@example.com`;
  const headers = { "Content-Type": "application/json", "X-XSRF-TOKEN": token };

  const regRes = http.post(
    `${BASE_URL}/api/auth/register`,
    JSON.stringify({ name: "K6 Smoke", email, password: "Password123" }),
    { headers }
  );
  check(regRes, { "register ok": (r) => r.status === 201 || r.status === 409 });

  const loginRes = http.post(
    `${BASE_URL}/api/auth/login`,
    JSON.stringify({ email, password: "Password123" }),
    { headers }
  );
  check(loginRes, { "login ok": (r) => r.status === 200 });
  return { userId: loginRes.json("id"), token };
}

export default function (data) {
  const health = http.get(`${BASE_URL}/actuator/health`);
  check(health, { "health UP": (r) => r.status === 200 });

  const csrfRes = http.get(`${BASE_URL}/api/auth/csrf`);
  const token = csrfRes.json("token") || data.token;
  const headers = { "Content-Type": "application/json", "X-XSRF-TOKEN": token };

  const email = `k6-vu-${__VU}-${Date.now()}@example.com`;
  const reg = http.post(
    `${BASE_URL}/api/auth/register`,
    JSON.stringify({ name: "Smoke VU", email, password: "Password123" }),
    { headers }
  );
  if (reg.status === 201) {
    const login = http.post(`${BASE_URL}/api/auth/login`, JSON.stringify({ email, password: "Password123" }), { headers });
    check(login, { "vu login ok": (r) => r.status === 200 });
    const tasks = http.get(`${BASE_URL}/api/tasks`);
    check(tasks, { "tasks 200": (r) => r.status === 200 });
  }
  sleep(1);
}
