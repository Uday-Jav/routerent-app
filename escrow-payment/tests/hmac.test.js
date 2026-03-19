const test = require("node:test");
const assert = require("node:assert/strict");
const { createHmacSignature, verifyHmacSignature } = require("../src/utils/hmac");

test("verifyHmacSignature accepts a valid sha256 signature", () => {
  const payload = JSON.stringify({ event: "payment.captured", amount: 1200 });
  const secret = "webhook_secret";
  const signature = createHmacSignature(payload, secret);

  assert.equal(verifyHmacSignature(payload, signature, secret), true);
});

test("verifyHmacSignature rejects tampered payloads", () => {
  const payload = JSON.stringify({ event: "payment.captured", amount: 1200 });
  const secret = "webhook_secret";
  const signature = createHmacSignature(payload, secret);

  assert.equal(verifyHmacSignature(`${payload}_changed`, signature, secret), false);
});
