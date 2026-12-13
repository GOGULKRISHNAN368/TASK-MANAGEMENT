import { api } from "./api.js";
import { bindLogoutButton, byNewest, formatDate, isOverdue, makeElement, showNotification } from "./utils.js";

export function calculateStats(users, tasks, today = new Date()) {
  return {
    users: users.length,
    tasks: tasks.length,
    pending: tasks.filter((task) => task.status === "PENDING").length,
    inProgress: tasks.filter((task) => task.status === "IN_PROGRESS").length,
    completed: tasks.filter((task) => task.status === "COMPLETED").length,
    overdue: tasks.filter((task) => isOverdue(task, today)).length
  };
}

export function renderRecentTasks(container, tasks) {
  container.replaceChildren();
  const recent = [...tasks].sort(byNewest).slice(0, 5);
  if (!recent.length) {
    const empty = makeElement("div", "No tasks have been created yet.", "empty-state");
    container.append(empty);
    return;
  }
  recent.forEach((task) => {
    const row = makeElement("div", undefined, "task-row");
    const details = makeElement("div");
    details.append(makeElement("div", task.title, "task-name"), makeElement("div", `${task.userName} · Due ${formatDate(task.dueDate)}`, "task-meta"));
    const status = makeElement("span", task.status.replaceAll("_", " "), `badge ${task.status.toLowerCase().replace("_", "-")}`);
    row.append(details, status);
    container.append(row);
  });
}

export function renderStats(stats) {
  const values = { "total-users": stats.users, "total-tasks": stats.tasks, "pending-tasks": stats.pending, "in-progress-tasks": stats.inProgress, "completed-tasks": stats.completed, "overdue-tasks": stats.overdue };
  Object.entries(values).forEach(([id, value]) => { const node = document.getElementById(id); if (node) node.textContent = value; });
}

export async function loadDashboard() {
  const notification = document.getElementById("notification");
  try {
    const [users, tasks] = await Promise.all([api.get("/api/users"), api.get("/api/tasks")]);
    renderStats(calculateStats(users, tasks));
    renderRecentTasks(document.getElementById("recent-tasks"), tasks);
  } catch (error) {
    showNotification(notification, error.message, "error");
  }
}

if (typeof document !== "undefined" && document.body?.dataset.page === "dashboard") {
  bindLogoutButton(document.getElementById("logout-button"), api);
  loadDashboard();
}
