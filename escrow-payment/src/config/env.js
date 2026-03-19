const path = require("path");
const dotenv = require("dotenv");

dotenv.config({
  path: process.env.ENV_FILE || path.resolve(process.cwd(), ".env"),
  quiet: true
});

function parseNumber(value, fallback) {
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : fallback;
}

function parseBoolean(value, fallback = false) {
  if (typeof value === "undefined") {
    return fallback;
  }

  return String(value).toLowerCase() === "true";
}

const env = {
  nodeEnv: process.env.NODE_ENV || "development",
  port: parseNumber(process.env.PORT, 8081),
  appUrl: process.env.APP_URL || "http://localhost:8081",
  uiUrl: process.env.UI_URL || "http://localhost:5173",
  databaseUrl: process.env.DATABASE_URL || "",
  db: {
    host: process.env.DB_HOST || "localhost",
    port: parseNumber(process.env.DB_PORT, 5432),
    name: process.env.DB_NAME || "escrow_payment",
    user: process.env.DB_USER || "postgres",
    password: process.env.DB_PASSWORD || "postgres",
    ssl: parseBoolean(process.env.DB_SSL, false)
  },
  jwtSecret: process.env.JWT_SECRET || "dev-only-secret-change-me",
  jwtExpiresIn: process.env.JWT_EXPIRES_IN || "7d",
  adminBootstrapSecret: process.env.ADMIN_BOOTSTRAP_SECRET || "",
  defaultCurrency: process.env.DEFAULT_CURRENCY || "INR",
  idempotencyWindowHours: parseNumber(process.env.IDEMPOTENCY_WINDOW_HOURS, 24),
  autoReleaseCron: process.env.AUTO_RELEASE_CRON || "0 * * * *",
  autoPayoutOnRelease: parseBoolean(process.env.AUTO_PAYOUT_ON_RELEASE, false),
  walletMinWithdrawal: parseNumber(process.env.WALLET_MIN_WITHDRAWAL, 100),
  platformFees: {
    rental: parseNumber(process.env.PLATFORM_RENTAL_FEE_PERCENT, 3),
    ride: parseNumber(process.env.PLATFORM_RIDE_FEE_PERCENT, 2)
  },
  razorpay: {
    keyId: process.env.RAZORPAY_KEY_ID || "",
    keySecret: process.env.RAZORPAY_KEY_SECRET || "",
    webhookSecret: process.env.RAZORPAY_WEBHOOK_SECRET || ""
  },
  razorpayX: {
    keyId: process.env.RAZORPAYX_KEY_ID || process.env.RAZORPAY_KEY_ID || "",
    keySecret: process.env.RAZORPAYX_KEY_SECRET || process.env.RAZORPAY_KEY_SECRET || "",
    accountNumber: process.env.RAZORPAYX_ACCOUNT_NUMBER || ""
  },
  allowMockRazorpay: parseBoolean(process.env.ALLOW_MOCK_RAZORPAY, false)
};

if (env.nodeEnv === "production" && env.jwtSecret === "dev-only-secret-change-me") {
  throw new Error("JWT_SECRET must be configured in production.");
}

module.exports = env;
