import fs from "node:fs";

const findingsPath = process.argv[2];
if (!findingsPath) {
  console.error("Usage: node .github/scripts/verify-ecr-scan.mjs <ecr-findings-json>");
  process.exit(1);
}

const data = JSON.parse(fs.readFileSync(findingsPath, "utf8"));
const status = data.imageScanStatus?.status || "UNKNOWN";
const counts = data.imageScanFindings?.findingSeverityCounts || {};

console.log("ECR Scan Status:", status, data.imageScanStatus?.description || "");
console.log("ECR Finding Counts:", JSON.stringify(counts));

if (status !== "COMPLETE") {
  console.error(`ECR scan did not complete cleanly: ${status}`);
  process.exit(1);
}

const critical = Number(counts.CRITICAL || 0);
const high = Number(counts.HIGH || 0);
if (critical > 0 || high > 0) {
  console.error(`ECR scan blocked deployment: CRITICAL=${critical}, HIGH=${high}`);
  process.exit(1);
}
