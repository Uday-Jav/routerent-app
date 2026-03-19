const express = require("express");
const RentalController = require("../controllers/rentalController");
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
  validateBookingAmount(TRANSACTION_TYPE.RENTAL),
  RentalController.initiatePayment
);
router.post("/complete/:bookingId", enforceIdempotency(), RentalController.completeBooking);
router.post("/dispute/:bookingId", enforceIdempotency(), RentalController.raiseDispute);

module.exports = router;
