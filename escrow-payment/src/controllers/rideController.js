const EscrowService = require("../services/escrowService");
const { success } = require("../utils/apiResponse");
const asyncHandler = require("../utils/asyncHandler");

const initiatePayment = asyncHandler(async (req, res) => {
  const result = await EscrowService.createEscrowOrder({
    booking: req.booking,
    initiatedBy: req.user.id,
    idempotencyKey: req.idempotencyKey,
    breakdown: req.amountBreakdown
  });

  return success(res, {
    statusCode: 201,
    message: "Ride escrow payment order created.",
    data: result
  });
});

const completeBooking = asyncHandler(async (req, res) => {
  const result = await EscrowService.completeTransactionByBooking(req.params.bookingId, {
    actorId: req.user.id,
    releaseToBank: Boolean(req.body?.releaseToBank),
    source: "ride completion endpoint"
  });

  return success(res, {
    message: "Ride booking completed and payout released.",
    data: result
  });
});

module.exports = {
  initiatePayment,
  completeBooking
};
