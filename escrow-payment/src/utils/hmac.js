const crypto = require("crypto");

function createHmacSignature(payload, secret) {
  return crypto.createHmac("sha256", secret).update(payload).digest("hex");
}

function verifyHmacSignature(payload, signature, secret) {
  if (!payload || !signature || !secret) {
    return false;
  }

  const expected = Buffer.from(createHmacSignature(payload, secret), "utf8");
  const actual = Buffer.from(signature, "utf8");

  if (expected.length !== actual.length) {
    return false;
  }

  return crypto.timingSafeEqual(expected, actual);
}

module.exports = {
  createHmacSignature,
  verifyHmacSignature
};
