import { api } from "./api.js";
import { clearFieldErrors, renderFieldErrors, validateTaskForm } from "./validation.js";
import { bindLogoutButton, formatDate, makeElement, showNotification } from "./utils.js";

let users = [];
let tasks = [];
let saving = false;

const statusOptions = ["PENDING", "IN_PROGRESS", "COMPLETED"];
const priorityOptions = ["LOW", "MEDIUM", "HIGH"];

export function buildTaskQuery(filters) {
  const params = new URLSearchParams();
  Object.entries(filters).forEach(([key, value]) => { if (value) params.set(key, value); });
  const query = params.toString(); return query ? `?${query}` : "";
}

function label(value) { return value.replaceAll("_", " ").toLowerCase().replace(/(^|\s)\S/g, (letter) => letter.toUpperCase()); }

function selectControl(values, current, className) {
  const select = document.createElement("select"); select.className = className;
  values.forEach((value) => { const option = makeElement("option", label(value)); option.value = value; option.selected = value === current; select.append(option); });
  return select;
}

export function renderTasks(container, items, onEdit, onDelete, onStatusChange, onPriorityChange) {
  container.replaceChildren();
  items.forEach((task) => {
    const row = document.createElement("tr");
    row.append(makeElement("td", task.id));
    const titleCell = makeElement("td"); titleCell.append(makeElement("div", task.title, "task-name")); if (task.description) titleCell.append(makeElement("div", task.description, "task-meta")); row.append(titleCell);
    row.append(makeElement("td", task.userName));
    const statusCell = makeElement("td"); const statusSelect = selectControl(statusOptions, task.status, "status-control"); statusSelect.setAttribute("aria-label", `Status for ${task.title}`); statusSelect.addEventListener("change", () => onStatusChange(task, statusSelect)); statusCell.append(statusSelect); row.append(statusCell);
    const priorityCell = makeElement("td"); const prioritySelect = selectControl(priorityOptions, task.priority, "priority-control"); prioritySelect.setAttribute("aria-label", `Priority for ${task.title}`); prioritySelect.addEventListener("change", () => onPriorityChange(task, prioritySelect)); priorityCell.append(prioritySelect); row.append(priorityCell);
    row.append(makeElement("td", formatDate(task.dueDate)));
    const actionCell = makeElement("td"); const actions = makeElement("div", undefined, "actions"); const edit = makeElement("button", "Edit", "button secondary small"); edit.type = "button"; edit.addEventListener("click", () => onEdit(task)); const remove = makeElement("button", "Delete", "button danger small"); remove.type = "button"; remove.addEventListener("click", () => onDelete(task)); actions.append(edit, remove); actionCell.append(actions); row.append(actionCell);
    container.append(row);
  });
}

function setFormOpen(open) { document.getElementById("task-form-panel").hidden = !open; if (open) document.getElementById("task-title").focus(); }

function resetForm() {
  const form = document.getElementById("task-form"); form.reset(); document.getElementById("task-id").value = ""; document.getElementById("task-status").value = "PENDING"; document.getElementById("task-priority").value = "MEDIUM"; document.getElementById("task-form-title").textContent = "Create task"; document.getElementById("save-task-button").textContent = "Save task"; clearFieldErrors(form);
}

function openEdit(task) {
  document.getElementById("task-id").value = task.id; document.getElementById("task-title").value = task.title; document.getElementById("task-description").value = task.description || ""; document.getElementById("task-status").value = task.status; document.getElementById("task-priority").value = task.priority; document.getElementById("task-due-date").value = task.dueDate || ""; document.getElementById("task-user-id").value = task.userId; document.getElementById("task-form-title").textContent = "Edit task"; document.getElementById("save-task-button").textContent = "Update task"; clearFieldErrors(document.getElementById("task-form")); setFormOpen(true);
}

function renderUsersInSelects() {
  const options = (select, emptyLabel) => { const selected = select.value; select.replaceChildren(makeElement("option", emptyLabel)); select.firstChild.value = ""; users.forEach((user) => { const option = makeElement("option", `${user.name} (${user.email})`); option.value = user.id; option.selected = String(user.id) === selected; select.append(option); }); };
  options(document.getElementById("task-user-id"), "Select a user"); options(document.getElementById("user-filter"), "All users");
}

async function removeTask(task) {
  if (!window.confirm(`Delete ${task.title}? This cannot be undone.`)) return;
  try { await api.delete(`/api/tasks/${task.id}`); showNotification(document.getElementById("notification"), "Task deleted."); await loadTasks(); }
  catch (error) { showNotification(document.getElementById("notification"), error.message, "error"); }
}

async function changeStatus(task, select) {
  try { select.disabled = true; await api.patch(`/api/tasks/${task.id}/status`, { status: select.value }); showNotification(document.getElementById("notification"), "Task status updated."); await loadTasks(); }
  catch (error) { select.value = task.status; showNotification(document.getElementById("notification"), error.message, "error"); }
  finally { select.disabled = false; }
}

async function changePriority(task, select) {
  try { select.disabled = true; await api.patch(`/api/tasks/${task.id}/priority`, { priority: select.value }); showNotification(document.getElementById("notification"), "Task priority updated."); await loadTasks(); }
  catch (error) { select.value = task.priority; showNotification(document.getElementById("notification"), error.message, "error"); }
  finally { select.disabled = false; }
}

export async function loadUsersForTasks() {
  users = await api.get("/api/users"); renderUsersInSelects();
}

export async function loadTasks() {
  const filters = { search: document.getElementById("task-search").value.trim(), status: document.getElementById("status-filter").value, priority: document.getElementById("priority-filter").value, userId: document.getElementById("user-filter").value, dueDate: document.getElementById("due-date-filter").value };
  try { tasks = await api.get(`/api/tasks${buildTaskQuery(filters)}`); renderTasks(document.getElementById("tasks-table-body"), tasks, openEdit, removeTask, changeStatus, changePriority); document.getElementById("tasks-empty").hidden = tasks.length > 0; }
  catch (error) { showNotification(document.getElementById("notification"), error.message, "error"); }
}

async function saveTask(event) {
  event.preventDefault(); if (saving) return;
  const form = event.currentTarget; const editing = Boolean(document.getElementById("task-id").value); const errors = validateTaskForm(form); renderFieldErrors(form, errors); if (Object.keys(errors).length) return;
  saving = true; const button = document.getElementById("save-task-button"); button.disabled = true;
  const payload = { title: document.getElementById("task-title").value.trim(), description: document.getElementById("task-description").value.trim() || null, status: document.getElementById("task-status").value, priority: document.getElementById("task-priority").value, dueDate: document.getElementById("task-due-date").value || null, userId: Number(document.getElementById("task-user-id").value) };
  try { if (editing) await api.put(`/api/tasks/${document.getElementById("task-id").value}`, payload); else await api.post("/api/tasks", payload); showNotification(document.getElementById("notification"), editing ? "Task updated." : "Task created."); resetForm(); setFormOpen(false); await loadTasks(); }
  catch (error) { renderFieldErrors(form, { ...errors, ...error.fieldErrors }); showNotification(document.getElementById("notification"), error.message, "error"); }
  finally { saving = false; button.disabled = false; }
}

export async function initTasksPage() {
  const form = document.getElementById("task-form");
  if (!form) return;
  bindLogoutButton(document.getElementById("logout-button"), api);
  document.getElementById("new-task-button").addEventListener("click", () => { resetForm(); setFormOpen(true); });
  document.getElementById("cancel-task-button").addEventListener("click", () => { resetForm(); setFormOpen(false); });
  document.getElementById("reset-task-button").addEventListener("click", () => { window.setTimeout(() => clearFieldErrors(form), 0); });
  form.addEventListener("submit", saveTask);
  ["task-search", "status-filter", "priority-filter", "user-filter", "due-date-filter"].forEach((id) =>
    document.getElementById(id).addEventListener(id === "task-search" ? "input" : "change", loadTasks));
  document.getElementById("clear-filters").addEventListener("click", () => {
    document.getElementById("task-search").value = "";
    document.getElementById("status-filter").value = "";
    document.getElementById("priority-filter").value = "";
    document.getElementById("user-filter").value = "";
    document.getElementById("due-date-filter").value = "";
    loadTasks();
  });
  try { await loadUsersForTasks(); await loadTasks(); }
  catch (error) { showNotification(document.getElementById("notification"), error.message, "error"); }
}

if (typeof document !== "undefined" && document.body?.dataset.page === "tasks") initTasksPage();
