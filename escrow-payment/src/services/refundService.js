const { v4: uuidv4 } = require("uuid");
const db = require("../config/db");
const env = require("../config/env");
const { getRazorpayClient } = require("../config/razorpay");
const BookingModel = require("../models/booking");
const TransactionModel = require("../models/transaction");
const WalletService = require("./walletService");
const AppError = require("../utils/appError");
const { BOOKING_STATUS, TRANSACTION_STATUS, WALLET_ENTRY_TYPE } = require("../utils/constants");
const logger = require("../utils/logger");

function buildMockRefund(paymentId, amount) {
  return {
    id: `rfnd_mock_${uuidv4()}`,
    payment_id: paymentId,
    amount: Math.round(amount * 100),
    status: "processed",
    created_at: new Date().toISOString(),
    mock: true
  };
}

async function createSourceRefund({ paymentId, amount, notes = null }) {
  if (env.allowMockRazorpay) {
    return buildMockRefund(paymentId, amount);
  }

  const razorpay = getRazorpayClient();
  return razorpay.payments.refund(paymentId, {
    amount: Math.round(amount * 100),
    notes: notes ? { reason: notes } : undefined
  });
}

async function refundTransaction(transactionId, { initiatedBy, notes = null, refundToSource = false }) {
  const transaction = await TransactionModel.findByIdDetailed(transactionId);

  if (!transaction) {
    throw new AppError("Transaction not found.", 404);
  }

  if ([TRANSACTION_STATUS.REFUNDED, TRANSACTION_STATUS.COMPLETED].includes(transaction.status)) {
    throw new AppError("This transaction can no longer be refunded through this endpoint.", 400);
  }

  return db.withTransaction(async (client) => {
    const wallet = await WalletService.creditWallet(
      {
        userId: transaction.user_id,
        amount: transaction.amount,
        transactionId: transaction.id,
        entryType: WALLET_ENTRY_TYPE.REFUND,
        note: notes || "Escrow refund credited to wallet"
      },
      client
    );

    let sourceRefund = null;

    if (refundToSource && transaction.razorpay_payment_id) {
      sourceRefund = await createSourceRefund({
        paymentId: transaction.razorpay_payment_id,
        amount: transaction.amount,
        notes
      });
      await TransactionModel.updatePaymentReferences(
        {
          transactionId: transaction.id,
          razorpayRefundId: sourceRefund.id,
          metadata: {
            sourceRefund
          }
        },
        client
      );
    }

    await TransactionModel.setStatus(
      {
        transactionId: transaction.id,
        status: TRANSACTION_STATUS.REFUNDED,
        notes: notes || "Transaction refunded",
        changedBy: initiatedBy
      },
      client
    );

    await BookingModel.updateStatus(transaction.booking_id, BOOKING_STATUS.CANCELLED, client);

    logger.info(
      {
        transactionId,
        initiatedBy,
        refundToSource
      },
      "Refund processed"
    );

    return {
      transactionId,
      wallet,
      sourceRefund
    };
  });
}

module.exports = {
  refundTransaction,
  createSourceRefund
};
