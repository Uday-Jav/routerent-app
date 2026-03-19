const { v4: uuidv4 } = require("uuid");
const db = require("../config/db");
const env = require("../config/env");
const { getRazorpayXClient } = require("../config/razorpay");
const UserModel = require("../models/user");
const WalletModel = require("../models/wallet");
const WalletService = require("./walletService");
const AppError = require("../utils/appError");
const { WALLET_ENTRY_TYPE } = require("../utils/constants");
const logger = require("../utils/logger");
const { roundMoney } = require("../utils/feeCalculator");

function buildMockPayout(userId, amount) {
  return {
    id: `pout_mock_${uuidv4()}`,
    userId,
    amount,
    status: "processed",
    mode: "IMPS",
    created_at: new Date().toISOString(),
    mock: true
  };
}

async function createBankPayout({ fundAccountId, amount, narration }) {
  if (env.allowMockRazorpay) {
    return buildMockPayout(fundAccountId, amount);
  }

  const client = getRazorpayXClient();
  const response = await client.post("/payouts", {
    account_number: env.razorpayX.accountNumber,
    fund_account_id: fundAccountId,
    amount: Math.round(amount * 100),
    currency: env.defaultCurrency,
    mode: "IMPS",
    purpose: "payout",
    queue_if_low_balance: true,
    narration
  });

  return response.data;
}

async function withdrawWalletBalanceToBank({
  userId,
  amount,
  transactionId = null,
  note = "Wallet withdrawal",
  enforceMinimum = false
}) {
  const safeAmount = roundMoney(amount);

  if (enforceMinimum && safeAmount < env.walletMinWithdrawal) {
    throw new AppError(`Minimum withdrawal amount is ${env.walletMinWithdrawal}.`, 400);
  }

  const user = await UserModel.findById(userId);

  if (!user) {
    throw new AppError("User not found for payout.", 404);
  }

  return db.withTransaction(async (client) => {
    const wallet = await WalletModel.findByUserIdForUpdate(userId, client);

    if (!wallet || wallet.balance < safeAmount) {
      throw new AppError("Insufficient wallet balance for withdrawal.", 400);
    }

    if (!user.razorpay_fund_account_id && !env.allowMockRazorpay) {
      throw new AppError("User fund account is not configured for RazorpayX payouts.", 400);
    }

    const payout = await createBankPayout({
      fundAccountId: user.razorpay_fund_account_id || `mock_fund_account_${user.id}`,
      amount: safeAmount,
      narration: note
    });

    const updatedWallet = await WalletService.debitWallet(
      {
        userId,
        amount: safeAmount,
        transactionId,
        entryType: WALLET_ENTRY_TYPE.WITHDRAWAL,
        note: `${note} | payoutId=${payout.id}`
      },
      client
    );

    logger.info(
      {
        userId,
        transactionId,
        payoutId: payout.id,
        amount: safeAmount
      },
      "Processed RazorpayX payout"
    );

    return {
      wallet: updatedWallet,
      payout
    };
  });
}

module.exports = {
  withdrawWalletBalanceToBank
};
