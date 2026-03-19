const { z } = require("zod");
const TransactionModel = require("../models/transaction");
const EscrowService = require("../services/escrowService");
const { success } = require("../utils/apiResponse");
const asyncHandler = require("../utils/asyncHandler");

const resolveSchema = z.object({
  resolution: z.enum(["RELEASE", "REFUND"]),
  notes: z.string().max(250).optional(),
  refundToSource: z.boolean().optional()
});

const resolveDispute = asyncHandler(async (req, res) => {
  const parsed = resolveSchema.parse(req.body);
  const result = await EscrowService.resolveDispute(req.params.transactionId, {
    resolution: parsed.resolution,
    adminId: req.user.id,
    notes: parsed.notes,
    refundToSource: Boolean(parsed.refundToSource)
  });

  return success(res, {
    message: "Dispute resolved successfully.",
    data: result
  });
});

const listTransactions = asyncHandler(async (req, res) => {
  const transactions = await TransactionModel.listAll({
    status: req.query.status,
    type: req.query.type,
    search: req.query.search,
    limit: req.query.limit,
    offset: req.query.offset,
    onlyDisputed: req.query.onlyDisputed === "true"
  });
  const summary = await TransactionModel.getPlatformFeeSummary();

  return success(res, {
    message: "Transactions fetched successfully.",
    data: transactions.rows,
    meta: {
      total: transactions.total,
      summary
    }
  });
});

module.exports = {
  resolveDispute,
  listTransactions
};
