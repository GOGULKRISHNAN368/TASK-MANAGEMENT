import { api } from "./api.js";
import { clearFieldErrors, renderFieldErrors, validateLoginForm, validateUserForm } from "./validation.js";
import { clearNotification, showNotification } from "./utils.js";

export function switchAuthMode(mode) {
  const loginForm = document.getElementById("login-form");
  const registerForm = document.getElementById("register-form");
  const tabLogin = document.getElementById("tab-login");
  const tabRegister = document.getElementById("tab-register");
  const heading = document.getElementById("auth-heading");
  const isRegister = mode === "register";

  loginForm.hidden = isRegister;
  registerForm.hidden = !isRegister;
  tabLogin.className = isRegister ? "button secondary small" : "button primary small";
  tabRegister.className = isRegister ? "button primary small" : "button secondary small";
  tabLogin.setAttribute("aria-selected", String(!isRegister));
  tabRegister.setAttribute("aria-selected", String(isRegister));
  heading.textContent = isRegister ? "Create account" : "Sign in";
  clearFieldErrors(loginForm);
  clearFieldErrors(registerForm);
  clearNotification(document.getElementById("notification"));
}

export async function handleLogin(event, navigate = (url) => window.location.assign(url)) {
  event.preventDefault();
  const form = event.currentTarget;
  const notification = document.getElementById("notification");
  const errors = validateLoginForm(form);
  renderFieldErrors(form, errors);
  if (Object.keys(errors).length) return;

  const button = document.getElementById("login-button");
  button.disabled = true;
  try {
    await api.post("/api/auth/login", {
      email: document.getElementById("login-email").value.trim(),
      password: document.getElementById("login-password").value
    });
    navigate("/");
  } catch (error) {
    renderFieldErrors(form, { ...errors, ...error.fieldErrors });
    showNotification(notification, error.message, "error");
  } finally {
    button.disabled = false;
  }
}

export async function handleRegister(event, navigate = (url) => window.location.assign(url)) {
  event.preventDefault();
  const form = event.currentTarget;
  const notification = document.getElementById("notification");
  const errors = validateUserForm(form, false, "register");
  renderFieldErrors(form, errors);
  if (Object.keys(errors).length) return;

  const button = document.getElementById("register-button");
  button.disabled = true;
  const email = document.getElementById("register-email").value.trim();
  const password = document.getElementById("register-password").value;
  try {
    await api.post("/api/auth/register", {
      name: document.getElementById("register-name").value.trim(),
      email,
      password
    });
    await api.post("/api/auth/login", { email, password });
    navigate("/");
  } catch (error) {
    renderFieldErrors(form, { ...errors, ...error.fieldErrors });
    showNotification(notification, error.message, "error");
  } finally {
    button.disabled = false;
  }
}

export function initLoginPage() {
  const loginForm = document.getElementById("login-form");
  const registerForm = document.getElementById("register-form");
  if (!loginForm || !registerForm) return;
  document.getElementById("tab-login").addEventListener("click", () => switchAuthMode("login"));
  document.getElementById("tab-register").addEventListener("click", () => switchAuthMode("register"));
  loginForm.addEventListener("submit", handleLogin);
  registerForm.addEventListener("submit", handleRegister);
}

if (typeof document !== "undefined" && document.body?.dataset.page === "login") {
  initLoginPage();
}
