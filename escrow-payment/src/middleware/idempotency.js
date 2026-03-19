const crypto = require("crypto");
const db = require("../config/db");
const env = require("../config/env");
const AppError = require("../utils/appError");
const asyncHandler = require("../utils/asyncHandler");

function buildRequestHash(req) {
  return crypto
    .createHash("sha256")
    .update(
      JSON.stringify({
        method: req.method,
        route: req.originalUrl,
        body: req.body || {}
      })
    )
    .digest("hex");
}

function enforceIdempotency({ required = true } = {}) {
  return asyncHandler(async (req, res, next) => {
    const idempotencyKey = req.get("Idempotency-Key") || req.body?.idempotencyKey;

    if (required && !idempotencyKey) {
      throw new AppError("Idempotency-Key header is required for this endpoint.", 400);
    }

    if (!idempotencyKey) {
      return next();
    }

    const route = `${req.method}:${req.baseUrl}${req.route?.path || req.path}`;
    const requestHash = buildRequestHash(req);
    req.idempotencyKey = idempotencyKey;

    await db.query(
      `
        DELETE FROM idempotency_requests
        WHERE
          idempotency_key = $1
          AND route = $2
          AND created_at < NOW() - ($3::int * INTERVAL '1 hour')
      `,
      [idempotencyKey, route, env.idempotencyWindowHours]
    );

    try {
      await db.query(
        `
          INSERT INTO idempotency_requests (idempotency_key, route, request_hash)
          VALUES ($1, $2, $3)
        `,
        [idempotencyKey, route, requestHash]
      );
    } catch (error) {
      if (error.code !== "23505") {
        throw error;
      }

      const existing = await db.query(
        `
          SELECT request_hash
          FROM idempotency_requests
          WHERE idempotency_key = $1 AND route = $2
          LIMIT 1
        `,
        [idempotencyKey, route]
      );

      const storedHash = existing.rows[0]?.request_hash;
      const message =
        storedHash && storedHash !== requestHash
          ? "This idempotency key was already used with a different request payload."
          : "Duplicate request rejected within the idempotency window.";

      throw new AppError(message, 409);
    }

    res.on("finish", async () => {
      try {
        await db.query(
          `
            UPDATE idempotency_requests
            SET status = $3, updated_at = NOW()
            WHERE idempotency_key = $1 AND route = $2
          `,
          [idempotencyKey, route, res.statusCode >= 500 ? "FAILED" : "COMPLETED"]
        );
      } catch (finishError) {
        req.log?.error?.(finishError);
      }
    });

    next();
  });
}

module.exports = {
  enforceIdempotency,
  buildRequestHash
};
