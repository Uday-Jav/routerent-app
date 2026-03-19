const express = require("express");
const PaymentController = require("../controllers/paymentController");
const { authenticate } = require("../middleware/auth");
const { enforceIdempotency } = require("../middleware/idempotency");
const { paymentLimiter } = require("../middleware/rateLimiter");

const paymentRouter = express.Router();
const payoutRouter = express.Router();

paymentRouter.use(authenticate);
paymentRouter.post("/create-order", paymentLimiter, enforceIdempotency(), PaymentController.createOrder);
paymentRouter.post("/refund/:transactionId", paymentLimiter, enforceIdempotency(), PaymentController.refundTransaction);
paymentRouter.get("/status/:transactionId", PaymentController.getTransactionStatus);

payoutRouter.use(authenticate);
payoutRouter.post("/release/:transactionId", paymentLimiter, enforceIdempotency(), PaymentController.releaseTransaction);

module.exports = {
  paymentRouter,
  payoutRouter
};
