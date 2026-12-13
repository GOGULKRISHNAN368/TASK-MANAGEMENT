import http from "k6/http";
import { check, sleep } from "k6";

const BASE_URL = __ENV.BASE_URL || "http://localhost:8080";

export const options = {
  stages: [
    { duration: "20s", target: 15 },
    { duration: "30s", target: 35 },
    { duration: "30s", target: 50 },
    { duration: "20s", target: 0 }
  ],
  thresholds: {
    http_req_failed: ["rate<0.05"],
    http_req_duration: ["p(95)<1500"]
  }
};

export default function () {
  const health = http.get(`${BASE_URL}/actuator/health`);
  check(health, { "health 200": (r) => r.status === 200 });

  const csrf = http.get(`${BASE_URL}/api/auth/csrf`);
  check(csrf, { "csrf 200": (r) => r.status === 200 });

  const loginPage = http.get(`${BASE_URL}/login.html`);
  check(loginPage, { "login page 200": (r) => r.status === 200 });

  sleep(0.2);
}
