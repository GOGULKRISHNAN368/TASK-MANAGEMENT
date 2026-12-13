const requestUrl = process.env.ACTIONS_ID_TOKEN_REQUEST_URL;
const requestToken = process.env.ACTIONS_ID_TOKEN_REQUEST_TOKEN;

if (!requestUrl || !requestToken) {
  console.error("OIDC token request variables are missing. Verify 'permissions: id-token: write' is set.");
  process.exit(1);
}

const separator = requestUrl.includes("?") ? "&" : "?";
const targetUrl = `${requestUrl}${separator}audience=sts.amazonaws.com`;

const response = await fetch(targetUrl, {
  headers: { Authorization: `bearer ${requestToken}` }
});

if (!response.ok) {
  console.error(`Failed to request OIDC token from GitHub: HTTP ${response.status}`);
  process.exit(1);
}

const body = await response.json();
const jwt = body?.value || "";
const parts = jwt.split(".");
if (parts.length !== 3) {
  console.error("Received malformed OIDC token payload.");
  process.exit(1);
}

const claims = JSON.parse(Buffer.from(parts[1], "base64url").toString("utf8"));

const expectedIss = "https://token.actions.githubusercontent.com";
const expectedAud = "sts.amazonaws.com";
const expectedSub = "repo:GOGULKRISHNAN368/TASK-MANAGEMENT:environment:production";

console.log("=== GitHub OIDC Token Claims (Sanitized) ===");
console.log(`sub: ${claims.sub ?? "<missing>"}`);
console.log(`aud: ${claims.aud ?? "<missing>"}`);
console.log(`iss: ${claims.iss ?? "<missing>"}`);
console.log(`repository: ${claims.repository ?? "<missing>"}`);
console.log(`repository_owner: ${claims.repository_owner ?? "<missing>"}`);
console.log(`environment: ${claims.environment ?? "<missing>"}`);
console.log(`ref: ${claims.ref ?? "<missing>"}`);
if (Object.hasOwn(claims, "job_workflow_ref")) {
  console.log(`job_workflow_ref: ${claims.job_workflow_ref}`);
}

console.log("=== IAM Trust Policy Comparison ===");
console.log(`expected_iss: ${expectedIss} (match=${claims.iss === expectedIss})`);
console.log(`expected_aud: ${expectedAud} (match=${claims.aud === expectedAud})`);
console.log(`expected_sub: ${expectedSub} (exact_match=${claims.sub === expectedSub})`);

if (claims.sub !== expectedSub) {
  if (typeof claims.sub === "string" && claims.sub.toLowerCase() === expectedSub.toLowerCase()) {
    console.log("DIAGNOSIS: Case mismatch between GitHub OIDC sub and expected IAM trust policy StringEquals.");
  } else {
    console.log("DIAGNOSIS: OIDC sub differs from standard repo:OWNER/REPO:environment:production format (possible custom GitHub OIDC sub template or missing environment).");
  }
}
