const test = require("node:test");
const assert = require("node:assert/strict");
const { buildRequestHash } = require("../src/middleware/idempotency");

test("buildRequestHash is stable for the same request payload", () => {
  const request = {
    method: "POST",
    originalUrl: "/api/payments/create-order",
    body: {
      bookingId: "b1",
      totalAmount: 2500
    }
  };

  assert.equal(buildRequestHash(request), buildRequestHash(request));
});

test("buildRequestHash changes when request body changes", () => {
  const baseline = buildRequestHash({
    method: "POST",
    originalUrl: "/api/payments/create-order",
    body: {
      bookingId: "b1",
      totalAmount: 2500
    }
  });

  const changed = buildRequestHash({
    method: "POST",
    originalUrl: "/api/payments/create-order",
    body: {
      bookingId: "b1",
      totalAmount: 2600
    }
  });

  assert.notEqual(baseline, changed);
});
