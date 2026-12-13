import fs from "node:fs";

const reportPath = process.argv[2];
if (!reportPath) {
  console.error("Usage: node .github/scripts/enforce-trivy-policy.mjs <trivy-json-report>");
  process.exit(1);
}

const report = JSON.parse(fs.readFileSync(reportPath, "utf8"));
let blocked = 0;
let unfixedHigh = 0;

for (const result of report.Results || []) {
  for (const vuln of result.Vulnerabilities || []) {
    const fixed = Boolean(vuln.FixedVersion && vuln.FixedVersion.trim());
    if ((fixed && (vuln.Severity === "HIGH" || vuln.Severity === "CRITICAL")) || vuln.Severity === "CRITICAL") {
      console.error(
        `BLOCKED [${result.Target}] ${vuln.VulnerabilityID} (${vuln.Severity}, fixed=${fixed}, fix=${vuln.FixedVersion || "none"}): ${vuln.PkgName}@${vuln.InstalledVersion}`
      );
      blocked++;
    } else if (vuln.Severity === "HIGH") {
      console.log(
        `REPORTED_UNFIXED [${result.Target}] ${vuln.VulnerabilityID} (${vuln.Severity}): ${vuln.PkgName}@${vuln.InstalledVersion}`
      );
      unfixedHigh++;
    }
  }
}

console.log(`Trivy policy summary (${reportPath}): blocked=${blocked}, unfixed_high_reported=${unfixedHigh}`);
if (blocked > 0) {
  process.exit(1);
}
