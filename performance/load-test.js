import http from "k6/http";
import { check, sleep } from "k6";

const BASE_URL = __ENV.BASE_URL || "http://localhost:8080";

export const options = {
  stages: [
    { duration: "30s", target: 10 },
    { duration: "1m", target: 15 },
    { duration: "30s", target: 0 }
  ],
  thresholds: {
    http_req_failed: ["rate<0.01"],
    http_req_duration: ["p(95)<800"]
  }
};

export default function () {
  const jar = http.cookieJar();
  const csrfRes = http.get(`${BASE_URL}/api/auth/csrf`);
  const token = csrfRes.json("token");
  const headers = { "Content-Type": "application/json", "X-XSRF-TOKEN": token };

  const email = `k6-load-${__VU}-${__ITER}-${Date.now()}@example.com`;
  const regRes = http.post(
    `${BASE_URL}/api/auth/register`,
    JSON.stringify({ name: "Load Tester", email, password: "Password123" }),
    { headers }
  );
  check(regRes, { "user created": (r) => r.status === 201 });
  const userId = regRes.json("id");

  const loginRes = http.post(
    `${BASE_URL}/api/auth/login`,
    JSON.stringify({ email, password: "Password123" }),
    { headers }
  );
  check(loginRes, { "logged in": (r) => r.status === 200 });

  const createTaskRes = http.post(
    `${BASE_URL}/api/tasks`,
    JSON.stringify({
      title: `Load Task ${__VU}-${__ITER}`,
      description: "Load test item",
      status: "PENDING",
      priority: "MEDIUM",
      userId
    }),
    { headers }
  );
  check(createTaskRes, { "task created": (r) => r.status === 201 });
  const taskId = createTaskRes.json("id");

  const listRes = http.get(`${BASE_URL}/api/tasks?status=PENDING`);
  check(listRes, { "tasks listed": (r) => r.status === 200 });

  if (taskId) {
    const delTask = http.del(`${BASE_URL}/api/tasks/${taskId}`, null, { headers });
    check(delTask, { "task deleted": (r) => r.status === 204 });
  }
  if (userId) {
    const delUser = http.del(`${BASE_URL}/api/users/${userId}`, null, { headers });
    check(delUser, { "user deleted": (r) => r.status === 204 });
  }
  jar.clear(BASE_URL);
  sleep(0.5);
}
