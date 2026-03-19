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
    message: "Rental escrow payment order created.",
    data: result
  });
});

const completeBooking = asyncHandler(async (req, res) => {
  const result = await EscrowService.completeTransactionByBooking(req.params.bookingId, {
    actorId: req.user.id,
    releaseToBank: Boolean(req.body?.releaseToBank),
    source: "rental completion endpoint"
  });

  return success(res, {
    message: "Rental booking completed and escrow settled.",
    data: result
  });
});

const raiseDispute = asyncHandler(async (req, res) => {
  const transaction = await EscrowService.raiseDispute(req.params.bookingId, {
    actorId: req.user.id,
    reason: req.body?.reason
  });

  return success(res, {
    message: "Rental dispute raised and funds frozen.",
    data: transaction
  });
});

module.exports = {
  initiatePayment,
  completeBooking,
  raiseDispute
};
