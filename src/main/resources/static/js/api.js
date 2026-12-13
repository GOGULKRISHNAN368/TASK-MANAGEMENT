export function readCsrfCookie(cookieString = document.cookie) {
  const match = cookieString
    .split(";")
    .map((part) => part.trim())
    .find((part) => part.startsWith("XSRF-TOKEN="));
  return match ? decodeURIComponent(match.slice("XSRF-TOKEN=".length)) : "";
}

async function resolveCsrfToken() {
  const existing = readCsrfCookie();
  if (existing) return existing;
  try {
    const response = await fetch("/api/auth/csrf", { credentials: "same-origin" });
    const data = await response.json();
    return readCsrfCookie() || data?.token || "";
  } catch {
    return "";
  }
}

export async function request(path, options = {}) {
  const method = (options.method || "GET").toUpperCase();
  const headers = {
    ...(options.body ? { "Content-Type": "application/json" } : {}),
    ...(options.headers || {})
  };
  if (method !== "GET" && !headers["X-XSRF-TOKEN"]) {
    const token = await resolveCsrfToken();
    if (token) headers["X-XSRF-TOKEN"] = token;
  }

  let response;
  try {
    response = await fetch(path, { ...options, credentials: "same-origin", headers });
  } catch (error) {
    throw new Error("Network error. Please check the server and try again.", { cause: error });
  }
  const raw = await response.text();
  let data = null;
  if (raw) {
    try {
      data = JSON.parse(raw);
    } catch {
      throw new Error("The server returned an invalid response.");
    }
  }
  if (!response.ok) {
    const error = new Error(data?.message || `Request failed with status ${response.status}`);
    error.status = response.status;
    error.fieldErrors = data?.fieldErrors || {};
    throw error;
  }
  return data;
}

export const api = {
  get: (path) => request(path),
  post: (path, body) => request(path, { method: "POST", body: JSON.stringify(body) }),
  put: (path, body) => request(path, { method: "PUT", body: JSON.stringify(body) }),
  patch: (path, body) => request(path, { method: "PATCH", body: JSON.stringify(body) }),
  delete: (path) => request(path, { method: "DELETE" })
};
