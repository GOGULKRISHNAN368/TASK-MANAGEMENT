import fs from "node:fs";
import path from "node:path";

const targetDir = process.argv[2] || path.join("target", "allure-results");
fs.mkdirSync(targetDir, { recursive: true });

const safeValue = (value, fallback) => {
  const trimmed = (value || "").trim();
  return trimmed ? trimmed.replace(/[\r\n=:#!]+/g, " ") : fallback;
};

const envLines = [
  "Application=Task Management API",
  "Spring.Boot=4.2.0",
  "Java.Version=21",
  "Database=MySQL 8.4 (Isolated Testcontainers / CI MySQL)",
  `Git.Branch=${safeValue(process.env.GITHUB_REF_NAME || process.env.GIT_BRANCH, "local")}`,
  `Git.Commit=${safeValue(process.env.GITHUB_SHA || process.env.GIT_COMMIT, "working-tree")}`,
  `Workflow.Run.ID=${safeValue(process.env.GITHUB_RUN_ID, "local")}`,
  `Execution.Timestamp=${new Date().toISOString()}`
];

fs.writeFileSync(path.join(targetDir, "environment.properties"), `${envLines.join("\n")}\n`, "utf8");

const categories = [
  {
    name: "Assertion / Product Defects",
    matchedStatuses: ["failed"],
    messageRegex: ".*(Assertion|Expect|Expected|AssertionError).*"
  },
  {
    name: "Broken / Infrastructure Errors",
    matchedStatuses: ["broken"],
    messageRegex: ".*"
  },
  {
    name: "Skipped Tests",
    matchedStatuses: ["skipped"]
  }
];

fs.writeFileSync(path.join(targetDir, "categories.json"), `${JSON.stringify(categories, null, 2)}\n`, "utf8");
console.log(`Prepared Allure metadata in ${targetDir}`);
