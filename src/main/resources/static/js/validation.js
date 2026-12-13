function value(form, id) {
  return form.querySelector(`#${id}`)?.value.trim() || "";
}

export function validateUserForm(form, editing = false, prefix = "user") {
  const errors = {};
  if (!value(form, `${prefix}-name`)) errors.name = "Name is required.";
  const email = value(form, `${prefix}-email`);
  if (!email) errors.email = "Email is required.";
  else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) errors.email = "Enter a valid email.";
  const password = value(form, `${prefix}-password`);
  if (!editing && !password) errors.password = "Password is required.";
  else if (password && (password.length < 8 || password.length > 72)) {
    errors.password = "Password must be between 8 and 72 characters.";
  }
  return errors;
}

export function validateLoginForm(form) {
  const errors = {};
  const email = value(form, "login-email");
  if (!email) errors.email = "Email is required.";
  else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) errors.email = "Enter a valid email.";
  if (!value(form, "login-password")) errors.password = "Password is required.";
  return errors;
}

export function validateTaskForm(form) {
  const errors = {};
  if (!value(form, "task-title")) errors.title = "Title is required.";
  if (!value(form, "task-status")) errors.status = "Status is required.";
  if (!value(form, "task-priority")) errors.priority = "Priority is required.";
  if (!value(form, "task-user-id")) errors.userId = "Assign the task to a user.";
  return errors;
}

export function renderFieldErrors(form, errors) {
  form.querySelectorAll("[data-error-for]").forEach((node) => {
    node.textContent = errors[node.dataset.errorFor] || "";
  });
}

export function clearFieldErrors(form) {
  renderFieldErrors(form, {});
}
