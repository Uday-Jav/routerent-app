const BookingModel = require("../models/booking");
const AppError = require("../utils/appError");
const asyncHandler = require("../utils/asyncHandler");
const { TRANSACTION_TYPE } = require("../utils/constants");
const { calculateBookingBreakdown, roundMoney } = require("../utils/feeCalculator");

function validateBookingAmount(type) {
  return asyncHandler(async (req, res, next) => {
    const bookingId = req.body.bookingId || req.params.bookingId;
    const booking = req.booking || (bookingId ? await BookingModel.findByIdDetailed(bookingId) : null);

    if (!booking) {
      throw new AppError("Booking not found for amount validation.", 404);
    }

    if (type && booking.type !== type) {
      throw new AppError(`This endpoint only accepts ${type.toLowerCase()} bookings.`, 400);
    }

    const breakdown = calculateBookingBreakdown(booking);

    if (typeof req.body.totalAmount !== "undefined" && roundMoney(req.body.totalAmount) !== breakdown.totalAmount) {
      throw new AppError("Amount validation failed. Server-side amount does not match client payload.", 400, {
        expected: breakdown.totalAmount
      });
    }

    if (
      booking.type === TRANSACTION_TYPE.RENTAL &&
      typeof req.body.securityDeposit !== "undefined" &&
      roundMoney(req.body.securityDeposit) !== breakdown.securityDeposit
    ) {
      throw new AppError("Security deposit mismatch.", 400, {
        expected: breakdown.securityDeposit
      });
    }

    req.amountBreakdown = breakdown;
    req.booking = booking;
    next();
  });
}

module.exports = {
  validateBookingAmount
};
