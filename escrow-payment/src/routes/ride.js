const express = require("express");
const RideController = require("../controllers/rideController");
const { authenticate } = require("../middleware/auth");
const { enforceIdempotency } = require("../middleware/idempotency");
const { paymentLimiter } = require("../middleware/rateLimiter");
const { validateBookingAmount } = require("../middleware/validateAmount");
const { TRANSACTION_TYPE } = require("../utils/constants");

const router = express.Router();

router.use(authenticate);
router.post(
  "/initiate-payment",
  paymentLimiter,
  enforceIdempotency(),
  validateBookingAmount(TRANSACTION_TYPE.RIDE),
  RideController.initiatePayment
);
router.post("/complete/:bookingId", enforceIdempotency(), RideController.completeBooking);

module.exports = router;
