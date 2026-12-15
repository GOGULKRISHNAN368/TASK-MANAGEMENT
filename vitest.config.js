import { defineConfig } from "vitest/config";

export default defineConfig({
  test: {
    environment: "jsdom",
    include: ["frontend-tests/unit/**/*.test.js"],
    reporters: [
      "default",
      ["allure-vitest/reporter", { resultsDir: "allure-results/frontend" }]
    ],
    coverage: {
      provider: "v8",
      reporter: ["text", "html", "lcov"],
      include: ["src/main/resources/static/js/**/*.js"],
      exclude: ["**/*.test.js"],
      thresholds: { statements: 100, branches: 100, functions: 100, lines: 100 }
    }
  }
});
