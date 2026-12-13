import js from "@eslint/js";

export default [
  { ignores: ["coverage/**", "playwright-report/**", "node_modules/**"] },
  js.configs.recommended,
  {
    files: ["src/main/resources/static/js/**/*.js", "frontend-tests/**/*.js"],
    languageOptions: {
      ecmaVersion: 2022,
      sourceType: "module",
      globals: {
        document: "readonly",
        window: "readonly",
        fetch: "readonly",
        URLSearchParams: "readonly",
        Intl: "readonly",
        console: "readonly",
        Response: "readonly",
        Event: "readonly"
      }
    },
    rules: { "no-unused-vars": ["error", { argsIgnorePattern: "^_" }] }
  },
  {
    files: [".github/scripts/**/*.mjs"],
    languageOptions: {
      ecmaVersion: 2022,
      sourceType: "module",
      globals: {
        process: "readonly",
        console: "readonly",
        fetch: "readonly",
        Buffer: "readonly"
      }
    }
  }
];
