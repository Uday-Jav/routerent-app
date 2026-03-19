const { z } = require("zod");
const BookingModel = require("../models/booking");
const TransactionModel = require("../models/transaction");
const EscrowService = require("../services/escrowService");
const RefundService = require("../services/refundService");
const { success } = require("../utils/apiResponse");
const AppError = require("../utils/appError");
const asyncHandler = require("../utils/asyncHandler");
const { verifyHmacSignature } = require("../utils/hmac");
const { TRANSACTION_TYPE, USER_ROLE } = require("../utils/constants");
const { calculateBookingBreakdown } = require("../utils/feeCalculator");
const env = require("../config/env");
const logger = require("../utils/logger");

const createOrderSchema = z.object({
  bookingId: z.string().uuid()
});

const refundSchema = z.object({
  notes: z.string().max(250).optional(),
  refundToSource: z.boolean().optional()
});

const releaseSchema = z.object({
  releaseToBank: z.boolean().optional()
});

const createOrder = asyncHandler(async (req, res) => {
  const parsed = createOrderSchema.parse(req.body);
  const booking = await BookingModel.findByIdDetailed(parsed.bookingId);

  if (!booking) {
    throw new AppError("Booking not found.", 404);
  }

  const result = await EscrowService.createEscrowOrder({
    booking,
    initiatedBy: req.user.id,
    idempotencyKey: req.idempotencyKey,
    breakdown: calculateBookingBreakdown(booking)
  });

  return success(res, {
    statusCode: 201,
    message: `${booking.type === TRANSACTION_TYPE.RENTAL ? "Rental" : "Ride"} order created.`,
    data: result
  });
});

const handleWebhook = asyncHandler(async (req, res) => {
  const rawBody = req.body instanceof Buffer ? req.body.toString("utf8") : JSON.stringify(req.body || {});
  const signature = req.get("x-razorpay-signature");

  if (!verifyHmacSignature(rawBody, signature, env.razorpay.webhookSecret)) {
    throw new AppError("Invalid Razorpay webhook signature.", 401);
  }

  const payload = JSON.parse(rawBody);
  const event = payload.event;

  logger.info({ event }, "Received Razorpay webhook");

  if (event === "payment.captured" || event === "order.paid") {
    const paymentEntity = payload.payload?.payment?.entity || {};
    await EscrowService.markPaymentEscrowed({
      orderId: paymentEntity.order_id,
      paymentId: paymentEntity.id,
      payload
    });
  }

  return success(res, {
    message: "Webhook processed successfully.",
    data: {
      event
    }
  });
});

const refundTransaction = asyncHandler(async (req, res) => {
  const parsed = refundSchema.parse(req.body || {});
  const transaction = await TransactionModel.findByIdDetailed(req.params.transactionId);

  if (!transaction) {
    throw new AppError("Transaction not found.", 404);
  }

  const canRefund = req.user.role === USER_ROLE.ADMIN || transaction.user_id === req.user.id;

  if (!canRefund) {
    throw new AppError("You do not have permission to refund this transaction.", 403);
  }

  const result = await RefundService.refundTransaction(req.params.transactionId, {
    initiatedBy: req.user.id,
    notes: parsed.notes,
    refundToSource: Boolean(parsed.refundToSource)
  });

  return success(res, {
    message: "Refund processed successfully.",
    data: result
  });
});

const releaseTransaction = asyncHandler(async (req, res) => {
  const parsed = releaseSchema.parse(req.body || {});
  const result = await EscrowService.releaseTransactionById(req.params.transactionId, {
    actorId: req.user.id,
    releaseToBank: parsed.releaseToBank ?? true,
    source: "payout release endpoint"
  });

  return success(res, {
    message: "Transaction released successfully.",
    data: result
  });
});

const getTransactionStatus = asyncHandler(async (req, res) => {
  const status = await EscrowService.getTransactionStatus(req.params.transactionId, req.user);

  return success(res, {
    message: "Transaction status fetched.",
    data: status
  });
});

module.exports = {
  createOrder,
  handleWebhook,
  refundTransaction,
  releaseTransaction,
  getTransactionStatus
};
