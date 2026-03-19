const express = require("express");
const cors = require("cors");
const helmet = require("helmet");
const env = require("./config/env");
const db = require("./config/db");
const logger = require("./utils/logger");
const { failure, success } = require("./utils/apiResponse");
const authRoutes = require("./routes/auth");
const rentalRoutes = require("./routes/rental");
const rideRoutes = require("./routes/ride");
const walletRoutes = require("./routes/wallet");
const adminRoutes = require("./routes/admin");
const { paymentRouter, payoutRouter } = require("./routes/payment");
const PaymentController = require("./controllers/paymentController");
const { startAutoReleaseJob } = require("./jobs/autoRelease");

const app = express();

app.use(helmet());
app.use(
  cors({
    origin: env.uiUrl,
    credentials: true
  })
);

app.post("/api/payments/webhook", express.raw({ type: "application/json" }), PaymentController.handleWebhook);

app.use(express.json());
app.use(express.urlencoded({ extended: false }));

app.use((req, res, next) => {
  req.log = logger.child({
    method: req.method,
    path: req.originalUrl
  });
  next();
});

app.get("/health", async (req, res, next) => {
  try {
    await db.healthCheck();
    return success(res, {
      message: "Escrow payment service is healthy.",
      data: {
        status: "ok",
        database: "connected"
      }
    });
  } catch (error) {
    return next(error);
  }
});

app.use("/api/auth", authRoutes);
app.use("/api/rentals", rentalRoutes);
app.use("/api/rides", rideRoutes);
app.use("/api/payments", paymentRouter);
app.use("/api/payouts", payoutRouter);
app.use("/api/wallet", walletRoutes);
app.use("/api/admin", adminRoutes);

app.use((req, res) => {
  return failure(res, {
    statusCode: 404,
    message: "Route not found."
  });
});

app.use((error, req, res, next) => {
  if (res.headersSent) {
    return next(error);
  }

  const isZodError = error?.name === "ZodError";
  const statusCode = error.statusCode || (isZodError ? 400 : 500);
  req.log?.error?.({ err: error }, "Request failed");

  return failure(res, {
    statusCode,
    message: statusCode >= 500 ? "Internal server error." : error.message,
    errors: error.details || error.issues || null
  });
});

async function start() {
  await db.healthCheck();
  app.listen(env.port, () => {
    logger.info(`Escrow payment API listening on port ${env.port}`);
  });
  startAutoReleaseJob();
}

if (require.main === module) {
  start().catch((error) => {
    logger.error({ err: error }, "Failed to start escrow payment service");
    process.exit(1);
  });
}

module.exports = app;
