const { z } = require("zod");
const WalletService = require("../services/walletService");
const PayoutService = require("../services/payoutService");
const { success } = require("../utils/apiResponse");
const asyncHandler = require("../utils/asyncHandler");

const withdrawSchema = z.object({
  amount: z.coerce.number().positive(),
  note: z.string().max(120).optional()
});

const getBalance = asyncHandler(async (req, res) => {
  const wallet = await WalletService.getWalletDashboard(req.user.id);

  return success(res, {
    message: "Wallet balance fetched successfully.",
    data: wallet
  });
});

const withdraw = asyncHandler(async (req, res) => {
  const parsed = withdrawSchema.parse(req.body);
  const result = await PayoutService.withdrawWalletBalanceToBank({
    userId: req.user.id,
    amount: parsed.amount,
    note: parsed.note || "Manual wallet withdrawal",
    enforceMinimum: true
  });

  return success(res, {
    message: "Withdrawal processed successfully.",
    data: result
  });
});

module.exports = {
  getBalance,
  withdraw
};
