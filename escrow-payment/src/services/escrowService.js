const { v4: uuidv4 } = require("uuid");
const db = require("../config/db");
const env = require("../config/env");
const { getRazorpayClient } = require("../config/razorpay");
const BookingModel = require("../models/booking");
const TransactionModel = require("../models/transaction");
const UserModel = require("../models/user");
const WalletService = require("./walletService");
const PayoutService = require("./payoutService");
const RefundService = require("./refundService");
const AppError = require("../utils/appError");
const logger = require("../utils/logger");
const {
  BOOKING_STATUS,
  DISPUTE_RESOLUTION,
  TRANSACTION_STATUS,
  TRANSACTION_TYPE,
  USER_ROLE,
  WALLET_ENTRY_TYPE
} = require("../utils/constants");
const { calculateBookingBreakdown, toPaise } = require("../utils/feeCalculator");

function buildMockOrder(booking, amount) {
  return {
    id: `order_mock_${uuidv4()}`,
    entity: "order",
    amount: toPaise(amount),
    currency: booking.currency || env.defaultCurrency,
    receipt: `booking_${booking.id}`,
    status: "created",
    mock: true
  };
}

function ensureTransactionReadableByUser(transaction, user) {
  if (!transaction) {
    throw new AppError("Transaction not found.", 404);
  }

  const canRead =
    user.role === USER_ROLE.ADMIN ||
    transaction.user_id === user.id ||
    transaction.provider_id === user.id;

  if (!canRead) {
    throw new AppError("You do not have access to this transaction.", 403);
  }
}

async function createRazorpayOrder(booking, breakdown) {
  if (env.allowMockRazorpay) {
    return buildMockOrder(booking, breakdown.totalAmount);
  }

  const razorpay = getRazorpayClient();
  return razorpay.orders.create({
    amount: toPaise(breakdown.totalAmount),
    currency: booking.currency || env.defaultCurrency,
    receipt: `booking_${booking.id}`,
    notes: {
      bookingId: booking.id,
      transactionType: booking.type
    }
  });
}

function resolveEscrowReleaseDate(booking) {
  return booking.end_at || booking.start_at || new Date(Date.now() + 24 * 60 * 60 * 1000).toISOString();
}

async function createEscrowOrder({ booking, initiatedBy, idempotencyKey, breakdown = null }) {
  if (!booking) {
    throw new AppError("Booking was not found for payment initiation.", 404);
  }

  if (booking.user_id !== initiatedBy) {
    throw new AppError("Only the booking owner can initiate this payment.", 403);
  }

  const existingTransaction = await TransactionModel.findByBookingId(booking.id);

  if (
    existingTransaction &&
    [TRANSACTION_STATUS.PENDING, TRANSACTION_STATUS.ESCROW, TRANSACTION_STATUS.COMPLETED].includes(existingTransaction.status)
  ) {
    throw new AppError("A transaction already exists for this booking.", 409, {
      transactionId: existingTransaction.id,
      status: existingTransaction.status
    });
  }

  const pricing = breakdown || calculateBookingBreakdown(booking);
  const order = await createRazorpayOrder(booking, pricing);

  const transaction = await db.withTransaction(async (client) => {
    return TransactionModel.createTransaction(
      {
        userId: initiatedBy,
        bookingId: booking.id,
        amount: pricing.totalAmount,
        platformFee: pricing.platformFee,
        netAmount: pricing.netAmount,
        status: TRANSACTION_STATUS.PENDING,
        type: booking.type,
        razorpayOrderId: order.id,
        escrowReleaseDate: resolveEscrowReleaseDate(booking),
        idempotencyKey,
        metadata: {
          breakdown: pricing,
          bookingSnapshot: {
            listingTitle: booking.listing_title,
            payerName: booking.payer_name,
            providerName: booking.provider_name
          }
        }
      },
      client
    );
  });

  logger.info(
    {
      bookingId: booking.id,
      transactionId: transaction.id,
      type: booking.type
    },
    "Created escrow order"
  );

  return {
    transaction,
    order,
    breakdown: pricing
  };
}

async function markPaymentEscrowed({ orderId, paymentId, payload }) {
  const transaction =
    (orderId ? await TransactionModel.findByRazorpayOrderId(orderId) : null) ||
    (paymentId ? await TransactionModel.findByRazorpayPaymentId(paymentId) : null);

  if (!transaction) {
    throw new AppError("No transaction found for this Razorpay payment event.", 404);
  }

  if ([TRANSACTION_STATUS.ESCROW, TRANSACTION_STATUS.COMPLETED].includes(transaction.status)) {
    return transaction;
  }

  return db.withTransaction(async (client) => {
    await TransactionModel.updatePaymentReferences(
      {
        transactionId: transaction.id,
        razorpayPaymentId: paymentId || null,
        metadata: {
          webhookPayload: payload
        }
      },
      client
    );

    const updatedTransaction = await TransactionModel.setStatus(
      {
        transactionId: transaction.id,
        status: TRANSACTION_STATUS.ESCROW,
        notes: "Payment captured and moved to escrow"
      },
      client
    );

    await BookingModel.updateStatus(transaction.booking_id, BOOKING_STATUS.ACTIVE, client);

    logger.info(
      {
        transactionId: transaction.id,
        bookingId: transaction.booking_id,
        paymentId
      },
      "Transaction moved to escrow"
    );

    return updatedTransaction;
  });
}

async function creditCompletionBalances(transaction, client) {
  if (transaction.type === TRANSACTION_TYPE.RENTAL) {
    const ownerWallet = await WalletService.creditWallet(
      {
        userId: transaction.provider_id,
        amount: transaction.net_amount,
        transactionId: transaction.id,
        entryType: WALLET_ENTRY_TYPE.PAYOUT,
        note: "Rental rent released from escrow"
      },
      client
    );

    const borrowerWallet = await WalletService.creditWallet(
      {
        userId: transaction.user_id,
        amount: transaction.security_deposit,
        transactionId: transaction.id,
        entryType: WALLET_ENTRY_TYPE.REFUND,
        note: "Rental security deposit returned to wallet"
      },
      client
    );

    return {
      ownerWallet,
      borrowerWallet
    };
  }

  const driverWallet = await WalletService.creditWallet(
    {
      userId: transaction.provider_id,
      amount: transaction.net_amount,
      transactionId: transaction.id,
      entryType: WALLET_ENTRY_TYPE.PAYOUT,
      note: "Ride payout released from escrow"
    },
    client
  );

  return {
    driverWallet
  };
}

async function withdrawProviderIfRequested(transaction, releaseToBank) {
  if (!releaseToBank && !env.autoPayoutOnRelease) {
    return null;
  }

  try {
    return await PayoutService.withdrawWalletBalanceToBank({
      userId: transaction.provider_id,
      amount: transaction.net_amount,
      transactionId: transaction.id,
      note: `${transaction.type} payout release`
    });
  } catch (error) {
    logger.error(
      {
        err: error,
        transactionId: transaction.id
      },
      "Escrow released to wallet but bank payout failed"
    );

    return {
      status: "wallet_only",
      error: error.message
    };
  }
}

async function completeTransactionByBooking(bookingId, { actorId, releaseToBank = false, source = "manual" }) {
  const transaction = await TransactionModel.findByBookingId(bookingId);

  if (!transaction) {
    throw new AppError("Transaction not found for this booking.", 404);
  }

  if (transaction.status !== TRANSACTION_STATUS.ESCROW) {
    throw new AppError("Only escrowed transactions can be completed.", 400);
  }

  if (transaction.dispute_raised_at) {
    throw new AppError("Disputed transactions cannot be completed until resolved.", 400);
  }

  const actor = await UserModel.findById(actorId);
  const isAuthorized =
    actor?.role === USER_ROLE.ADMIN ||
    transaction.provider_id === actorId ||
    transaction.user_id === actorId;

  if (!isAuthorized) {
    throw new AppError("You cannot complete this booking.", 403);
  }

  const result = await db.withTransaction(async (client) => {
    const balances = await creditCompletionBalances(transaction, client);

    await BookingModel.updateStatus(transaction.booking_id, BOOKING_STATUS.COMPLETED, client);
    const updatedTransaction = await TransactionModel.setStatus(
      {
        transactionId: transaction.id,
        status: TRANSACTION_STATUS.COMPLETED,
        notes: `Funds released from escrow via ${source}`,
        changedBy: actorId
      },
      client
    );

    return {
      transaction: {
        ...transaction,
        ...updatedTransaction
      },
      balances
    };
  });

  const payout = await withdrawProviderIfRequested(transaction, releaseToBank);

  logger.info(
    {
      transactionId: transaction.id,
      bookingId,
      releaseToBank: Boolean(payout)
    },
    "Completed escrow transaction"
  );

  return {
    ...result,
    payout
  };
}

async function raiseDispute(bookingId, { actorId, reason }) {
  const transaction = await TransactionModel.findByBookingId(bookingId);

  if (!transaction) {
    throw new AppError("Transaction not found for this booking.", 404);
  }

  if (transaction.status !== TRANSACTION_STATUS.ESCROW) {
    throw new AppError("Only escrowed transactions can be disputed.", 400);
  }

  const actor = await UserModel.findById(actorId);
  const isAuthorized =
    actor?.role === USER_ROLE.ADMIN ||
    transaction.provider_id === actorId ||
    transaction.user_id === actorId;

  if (!isAuthorized) {
    throw new AppError("You cannot raise a dispute on this transaction.", 403);
  }

  return db.withTransaction(async (client) => {
    if (transaction.type === TRANSACTION_TYPE.RENTAL) {
      await WalletService.lockFunds(
        {
          userId: transaction.provider_id,
          amount: transaction.net_amount,
          transactionId: transaction.id,
          note: "Rental payout frozen due to dispute"
        },
        client
      );

      if (transaction.security_deposit > 0) {
        await WalletService.lockFunds(
          {
            userId: transaction.user_id,
            amount: transaction.security_deposit,
            transactionId: transaction.id,
            note: "Rental deposit frozen due to dispute"
          },
          client
        );
      }
    } else {
      await WalletService.lockFunds(
        {
          userId: transaction.provider_id,
          amount: transaction.net_amount,
          transactionId: transaction.id,
          note: "Ride payout frozen due to dispute"
        },
        client
      );
    }

    await BookingModel.updateStatus(transaction.booking_id, BOOKING_STATUS.DISPUTED, client);

    const updatedTransaction = await TransactionModel.setStatus(
      {
        transactionId: transaction.id,
        status: TRANSACTION_STATUS.DISPUTED,
        notes: reason || "Dispute raised",
        changedBy: actorId,
        disputeRaisedAt: new Date().toISOString()
      },
      client
    );

    logger.warn(
      {
        transactionId: transaction.id,
        bookingId,
        actorId
      },
      "Transaction moved to disputed state"
    );

    return updatedTransaction;
  });
}

async function unlockDisputeBalances(transaction, client) {
  if (transaction.type === TRANSACTION_TYPE.RENTAL) {
    await WalletService.unlockFunds(
      {
        userId: transaction.provider_id,
        amount: transaction.net_amount,
        transactionId: transaction.id,
        note: "Rental dispute lock released"
      },
      client
    );

    if (transaction.security_deposit > 0) {
      await WalletService.unlockFunds(
        {
          userId: transaction.user_id,
          amount: transaction.security_deposit,
          transactionId: transaction.id,
          note: "Rental deposit dispute lock released"
        },
        client
      );
    }
  } else {
    await WalletService.unlockFunds(
      {
        userId: transaction.provider_id,
        amount: transaction.net_amount,
        transactionId: transaction.id,
        note: "Ride dispute lock released"
      },
      client
    );
  }
}

async function resolveDispute(transactionId, { resolution, adminId, notes = null, refundToSource = false }) {
  const transaction = await TransactionModel.findByIdDetailed(transactionId);

  if (!transaction) {
    throw new AppError("Transaction not found.", 404);
  }

  if (transaction.status !== TRANSACTION_STATUS.DISPUTED) {
    throw new AppError("Only disputed transactions can be resolved.", 400);
  }

  if (![DISPUTE_RESOLUTION.RELEASE, DISPUTE_RESOLUTION.REFUND].includes(resolution)) {
    throw new AppError("Unsupported dispute resolution action.", 400);
  }

  if (resolution === DISPUTE_RESOLUTION.REFUND) {
    await db.withTransaction(async (client) => {
      await unlockDisputeBalances(transaction, client);
    });

    return RefundService.refundTransaction(transactionId, {
      initiatedBy: adminId,
      notes: notes || "Admin resolved dispute with refund",
      refundToSource
    });
  }

  const result = await db.withTransaction(async (client) => {
    await unlockDisputeBalances(transaction, client);
    const balances = await creditCompletionBalances(transaction, client);

    await BookingModel.updateStatus(transaction.booking_id, BOOKING_STATUS.COMPLETED, client);
    const updatedTransaction = await TransactionModel.setStatus(
      {
        transactionId: transaction.id,
        status: TRANSACTION_STATUS.COMPLETED,
        notes: notes || "Admin resolved dispute and released funds",
        changedBy: adminId,
        disputeRaisedAt: null
      },
      client
    );

    return {
      transaction: {
        ...transaction,
        ...updatedTransaction
      },
      balances
    };
  });

  const payout = await withdrawProviderIfRequested(transaction, true);

  logger.info(
    {
      transactionId,
      adminId,
      resolution
    },
    "Resolved dispute"
  );

  return {
    ...result,
    payout
  };
}

async function releaseTransactionById(transactionId, { actorId, releaseToBank = true, source = "manual payout" }) {
  const transaction = await TransactionModel.findByIdDetailed(transactionId);
  const actor = await UserModel.findById(actorId);

  if (!transaction) {
    throw new AppError("Transaction not found.", 404);
  }

  const canRelease =
    actor?.role === USER_ROLE.ADMIN ||
    transaction.provider_id === actorId ||
    transaction.user_id === actorId;

  if (!canRelease) {
    throw new AppError("You do not have permission to release this transaction.", 403);
  }

  if (transaction.status === TRANSACTION_STATUS.DISPUTED) {
    throw new AppError("Disputed transactions cannot be released.", 400);
  }

  if (transaction.status === TRANSACTION_STATUS.COMPLETED) {
    return {
      transaction,
      payout: await PayoutService.withdrawWalletBalanceToBank({
        userId: transaction.provider_id,
        amount: transaction.net_amount,
        transactionId: transaction.id,
        note: `${transaction.type} payout release`
      })
    };
  }

  return completeTransactionByBooking(transaction.booking_id, {
    actorId,
    releaseToBank,
    source
  });
}

async function getTransactionStatus(transactionId, user) {
  const transaction = await TransactionModel.findByIdDetailed(transactionId);
  ensureTransactionReadableByUser(transaction, user);
  const history = await TransactionModel.findHistory(transactionId);

  return {
    transaction,
    history
  };
}

async function autoReleaseDueTransactions() {
  const dueTransactions = await TransactionModel.findEscrowDueForRelease(100);
  const results = [];

  for (const transaction of dueTransactions) {
    try {
      const releaseResult = await releaseTransactionById(transaction.id, {
        actorId: transaction.provider_id,
        releaseToBank: env.autoPayoutOnRelease,
        source: "auto-release job"
      });

      logger.info(
        {
          transactionId: transaction.id,
          bookingId: transaction.booking_id
        },
        "Auto-released escrow transaction"
      );

      results.push({
        transactionId: transaction.id,
        status: "released",
        result: releaseResult
      });
    } catch (error) {
      logger.error(
        {
          err: error,
          transactionId: transaction.id
        },
        "Failed to auto-release escrow transaction"
      );

      results.push({
        transactionId: transaction.id,
        status: "failed",
        error: error.message
      });
    }
  }

  return results;
}

module.exports = {
  createEscrowOrder,
  markPaymentEscrowed,
  completeTransactionByBooking,
  raiseDispute,
  resolveDispute,
  releaseTransactionById,
  getTransactionStatus,
  autoReleaseDueTransactions
};
