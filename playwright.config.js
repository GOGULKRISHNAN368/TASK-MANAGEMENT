import { defineConfig, devices } from "@playwright/test";

export default defineConfig({
  testDir: "./frontend-tests/e2e",
  fullyParallel: true,
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 2 : 0,
  reporter: [
    ["html", { open: "never" }],
    ["list"],
    ["allure-playwright", { resultsDir: "allure-results/e2e", detail: true, suiteTitle: true }]
  ],
  use: { baseURL: process.env.BASE_URL || "http://localhost:8080", trace: "retain-on-failure", screenshot: "only-on-failure" },
  projects: [{ name: "chromium", use: { ...devices["Desktop Chrome"] } }, { name: "mobile", use: { ...devices["Pixel 5"] } }]
});
