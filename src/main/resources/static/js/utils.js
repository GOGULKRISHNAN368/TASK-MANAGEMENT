export function formatDate(value) {
  if (!value) return "—";
  const date = new Date(`${value}T00:00:00`);
  return Number.isNaN(date.getTime()) ? value : new Intl.DateTimeFormat(undefined, { dateStyle: "medium" }).format(date);
}

export function formatDateTime(value) {
  if (!value) return "—";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" }).format(date);
}

export function isOverdue(task, today = new Date()) {
  if (!task?.dueDate || task.status === "COMPLETED") return false;
  const due = new Date(`${task.dueDate}T23:59:59`);
  const current = new Date(today);
  current.setHours(0, 0, 0, 0);
  return due < current;
}

export function byNewest(a, b) {
  return new Date(b.createdAt || 0).getTime() - new Date(a.createdAt || 0).getTime();
}

export function makeElement(tag, text, className = "") {
  const element = document.createElement(tag);
  if (text !== undefined && text !== null) element.textContent = text;
  if (className) element.className = className;
  return element;
}

export function showNotification(element, message, type = "success") {
  if (!element) return;
  element.textContent = message;
  element.className = `notification show ${type}`;
}

export function clearNotification(element) {
  if (!element) return;
  element.textContent = "";
  element.className = "notification";
}

export function bindLogoutButton(button, apiClient, navigate = (url) => window.location.assign(url)) {
  if (!button) return;
  button.addEventListener("click", async () => {
    try {
      await apiClient.post("/api/auth/logout", {});
    } catch {
      // Ignore network/session errors on sign-out and return to login.
    }
    navigate("/login.html");
  });
}
