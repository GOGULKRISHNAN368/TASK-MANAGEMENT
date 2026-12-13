import { describe, expect, it } from "vitest";
import {
  clearFieldErrors,
  renderFieldErrors,
  validateLoginForm,
  validateTaskForm,
  validateUserForm
} from "../../src/main/resources/static/js/validation.js";

function userForm(values = {}, prefix = "user") {
  document.body.innerHTML = `<form id="f">
    <input id="${prefix}-name" value="${values.name || ""}">
    <input id="${prefix}-email" value="${values.email || ""}">
    <input id="${prefix}-password" value="${values.password || ""}">
    <span data-error-for="name"></span>
    <span data-error-for="email"></span>
    <span data-error-for="password"></span>
  </form>`;
  return document.getElementById("f");
}

function loginForm(values = {}) {
  document.body.innerHTML = `<form id="f">
    <input id="login-email" value="${values.email || ""}">
    <input id="login-password" value="${values.password || ""}">
    <span data-error-for="email"></span>
    <span data-error-for="password"></span>
  </form>`;
  return document.getElementById("f");
}

function taskForm(values = {}) {
  document.body.innerHTML = `<form id="f">
    <input id="task-title" value="${values.title || ""}">
    <textarea id="task-description"></textarea>
    <select id="task-status"><option value="">Select</option><option value="PENDING">Pending</option></select>
    <select id="task-priority"><option value="">Select</option><option value="HIGH">High</option></select>
    <select id="task-user-id"><option value="">Select</option><option value="1">One</option></select>
    <span data-error-for="title"></span>
    <span data-error-for="status"></span>
    <span data-error-for="priority"></span>
    <span data-error-for="userId"></span>
  </form>`;
  return document.getElementById("f");
}

describe("form validation", () => {
  it("validates required and formatted user fields", () => {
    expect(validateUserForm(userForm())).toEqual({
      name: "Name is required.",
      email: "Email is required.",
      password: "Password is required."
    });
    expect(validateUserForm(userForm({ name: "A", email: "bad", password: "short" }))).toMatchObject({
      email: "Enter a valid email.",
      password: expect.any(String)
    });
    expect(validateUserForm(userForm({ name: "A", email: "a@example.com", password: "x".repeat(73) }))).toMatchObject({
      password: expect.any(String)
    });
  });

  it("accepts a valid create, register prefix, and optional edit password", () => {
    expect(validateUserForm(userForm({ name: "A", email: "a@example.com", password: "password1" }))).toEqual({});
    expect(validateUserForm(userForm({ name: "A", email: "a@example.com", password: "password1" }, "register"), false, "register")).toEqual({});
    expect(validateUserForm(userForm({ name: "A", email: "a@example.com" }), true)).toEqual({});
  });

  it("validates login credentials", () => {
    expect(validateLoginForm(loginForm())).toEqual({
      email: "Email is required.",
      password: "Password is required."
    });
    expect(validateLoginForm(loginForm({ email: "bad", password: "pw" }))).toEqual({
      email: "Enter a valid email."
    });
    expect(validateLoginForm(loginForm({ email: "a@example.com", password: "password1" }))).toEqual({});
  });

  it("validates task ownership and required fields", () => {
    expect(validateTaskForm(taskForm())).toMatchObject({
      title: expect.any(String),
      status: expect.any(String),
      priority: expect.any(String),
      userId: expect.any(String)
    });
    const form = taskForm({ title: "Do it" });
    form.querySelector("#task-status").value = "PENDING";
    form.querySelector("#task-priority").value = "HIGH";
    form.querySelector("#task-user-id").value = "1";
    expect(validateTaskForm(form)).toEqual({});
  });

  it("renders and clears server field errors", () => {
    const form = userForm();
    renderFieldErrors(form, { name: "Bad name" });
    expect(form.querySelector('[data-error-for="name"]').textContent).toBe("Bad name");
    clearFieldErrors(form);
    expect(form.querySelector('[data-error-for="name"]').textContent).toBe("");
  });
});
