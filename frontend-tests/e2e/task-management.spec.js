import { expect, test } from "@playwright/test";

test.describe("task management end-to-end flow", () => {
  test("redirects unauthenticated users to login and validates forms", async ({ page }) => {
    await page.goto("/");
    await expect(page).toHaveURL(/\/login\.html$/);
    await expect(page.getByRole("heading", { name: "Sign in" })).toBeVisible();

    await page.getByRole("button", { name: "Sign in", exact: true }).last().click();
    await expect(page.locator('#login-form [data-error-for="email"]')).toHaveText("Email is required.");

    await page.getByRole("tab", { name: "Create account" }).click();
    await expect(page.getByRole("heading", { name: "Create account" })).toBeVisible();
  });

  test("registers, navigates, creates user and task, and signs out", async ({ page }, testInfo) => {
    const suffix = `${Date.now()}-${testInfo.project.name}`;
    const email = `e2e-${suffix}@example.com`;
    const taskTitle = `Playwright Task ${suffix}`;

    await page.goto("/login.html");
    await page.getByRole("tab", { name: "Create account" }).click();
    await page.locator("#register-name").fill("E2E Intern");
    await page.locator("#register-email").fill(email);
    await page.locator("#register-password").fill("Password123");
    await page.locator("#register-button").click();

    await expect(page).toHaveURL(/\/$/);
    await expect(page.getByRole("heading", { name: "Dashboard" })).toBeVisible();

    await page.getByRole("link", { name: "Tasks", exact: true }).click();
    await expect(page.getByRole("heading", { name: "Task management" })).toBeVisible();

    await page.getByRole("button", { name: "Create task" }).click();
    await page.locator("#task-title").fill(taskTitle);
    await page.locator("#task-user-id").selectOption({ index: 1 });
    await page.locator("#save-task-button").click();
    await expect(page.getByText(taskTitle)).toBeVisible();

    await page.getByRole("button", { name: "Sign out" }).click();
    await expect(page).toHaveURL(/\/login\.html$/);
  });
});
