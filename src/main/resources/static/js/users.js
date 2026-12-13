import { api } from "./api.js";
import { clearFieldErrors, renderFieldErrors, validateUserForm } from "./validation.js";
import { bindLogoutButton, formatDateTime, makeElement, showNotification } from "./utils.js";

let users = [];
let saving = false;

export function filterUsers(items, query) {
  const text = query.trim().toLowerCase();
  return text ? items.filter((user) => `${user.name} ${user.email}`.toLowerCase().includes(text)) : items;
}

export function renderUsers(container, items, onEdit, onDelete) {
  container.replaceChildren();
  items.forEach((user) => {
    const row = document.createElement("tr");
    [user.id, user.name, user.email, formatDateTime(user.createdAt)].forEach((value) => row.append(makeElement("td", value)));
    const actions = makeElement("td");
    const actionGroup = makeElement("div", undefined, "actions");
    const edit = makeElement("button", "Edit", "button secondary small"); edit.type = "button"; edit.dataset.action = "edit"; edit.dataset.id = user.id;
    const remove = makeElement("button", "Delete", "button danger small"); remove.type = "button"; remove.dataset.action = "delete"; remove.dataset.id = user.id;
    edit.addEventListener("click", () => onEdit(user)); remove.addEventListener("click", () => onDelete(user));
    actionGroup.append(edit, remove); actions.append(actionGroup); row.append(actions); container.append(row);
  });
}

function setFormOpen(open) { document.getElementById("user-form-panel").hidden = !open; if (open) document.getElementById("user-name").focus(); }

function resetForm() {
  const form = document.getElementById("user-form"); form.reset(); document.getElementById("user-id").value = "";
  document.getElementById("user-form-title").textContent = "Add user"; document.getElementById("save-user-button").textContent = "Save user";
  document.getElementById("password-help").textContent = "At least 8 characters."; clearFieldErrors(form);
}

function openEdit(user) {
  const form = document.getElementById("user-form");
  document.getElementById("user-id").value = user.id; document.getElementById("user-name").value = user.name; document.getElementById("user-email").value = user.email; document.getElementById("user-password").value = "";
  document.getElementById("user-form-title").textContent = "Edit user"; document.getElementById("save-user-button").textContent = "Update user"; document.getElementById("password-help").textContent = "Leave blank to keep the current password.";
  clearFieldErrors(form); setFormOpen(true);
}

async function removeUser(user) {
  if (!window.confirm(`Delete ${user.name}? This cannot be undone.`)) return;
  try { await api.delete(`/api/users/${user.id}`); showNotification(document.getElementById("notification"), "User deleted."); await loadUsers(); }
  catch (error) { showNotification(document.getElementById("notification"), error.message, "error"); }
}

export async function loadUsers() {
  try { users = await api.get("/api/users"); renderUserPage(); }
  catch (error) { showNotification(document.getElementById("notification"), error.message, "error"); }
}

function renderUserPage() {
  const query = document.getElementById("user-search").value;
  const filtered = filterUsers(users, query);
  renderUsers(document.getElementById("users-table-body"), filtered, openEdit, removeUser);
  document.getElementById("user-count").textContent = `${filtered.length} of ${users.length} users`;
  document.getElementById("users-empty").hidden = filtered.length > 0;
}

async function saveUser(event) {
  event.preventDefault(); if (saving) return;
  const form = event.currentTarget; const editing = Boolean(document.getElementById("user-id").value); const errors = validateUserForm(form, editing); renderFieldErrors(form, errors);
  if (Object.keys(errors).length) return;
  saving = true; const button = document.getElementById("save-user-button"); button.disabled = true;
  const payload = { name: document.getElementById("user-name").value.trim(), email: document.getElementById("user-email").value.trim() };
  const password = document.getElementById("user-password").value; if (!editing || password) payload.password = password;
  try {
    if (editing) await api.put(`/api/users/${document.getElementById("user-id").value}`, payload); else await api.post("/api/users", payload);
    showNotification(document.getElementById("notification"), editing ? "User updated." : "User created."); resetForm(); setFormOpen(false); await loadUsers();
  } catch (error) { renderFieldErrors(form, { ...errors, ...error.fieldErrors }); showNotification(document.getElementById("notification"), error.message, "error"); }
  finally { saving = false; button.disabled = false; }
}

export function initUsersPage() {
  const form = document.getElementById("user-form");
  if (!form) return;
  bindLogoutButton(document.getElementById("logout-button"), api);
  document.getElementById("new-user-button").addEventListener("click", () => { resetForm(); setFormOpen(true); });
  document.getElementById("cancel-user-button").addEventListener("click", () => { resetForm(); setFormOpen(false); });
  document.getElementById("reset-user-button").addEventListener("click", () => { window.setTimeout(() => clearFieldErrors(form), 0); });
  document.getElementById("user-search").addEventListener("input", renderUserPage);
  form.addEventListener("submit", saveUser);
  loadUsers();
}

if (typeof document !== "undefined" && document.body?.dataset.page === "users") initUsersPage();
