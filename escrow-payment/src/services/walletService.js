const db = require("../config/db");
const env = require("../config/env");
const WalletModel = require("../models/wallet");
const AppError = require("../utils/appError");
const { WALLET_ENTRY_TYPE } = require("../utils/constants");
const { roundMoney } = require("../utils/feeCalculator");

async function ensureWalletForUser(userId, currency = env.defaultCurrency, client) {
  return WalletModel.ensureWallet(userId, currency, client);
}

async function getWalletOrThrow(userId, client, forUpdate = false) {
  const wallet = forUpdate
    ? await WalletModel.findByUserIdForUpdate(userId, client)
    : await WalletModel.findByUserId(userId, client);

  if (!wallet) {
    throw new AppError("Wallet not found for the requested user.", 404);
  }

  return wallet;
}

async function creditWallet({ userId, amount, transactionId = null, entryType = WALLET_ENTRY_TYPE.CREDIT, note = null }, client) {
  const safeAmount = roundMoney(amount);
  const wallet = await ensureWalletForUser(userId, env.defaultCurrency, client);
  const updatedWallet = await WalletModel.updateBalances({ walletId: wallet.id, balanceDelta: safeAmount }, client);

  await WalletModel.addWalletEntry(
    {
      walletId: wallet.id,
      transactionId,
      entryType,
      amount: safeAmount,
      balanceAfter: updatedWallet.balance,
      note
    },
    client
  );

  return updatedWallet;
}

async function debitWallet({ userId, amount, transactionId = null, entryType = WALLET_ENTRY_TYPE.DEBIT, note = null }, client) {
  const safeAmount = roundMoney(amount);
  const wallet = await getWalletOrThrow(userId, client, true);

  if (wallet.balance < safeAmount) {
    throw new AppError("Insufficient wallet balance.", 400, {
      availableBalance: wallet.balance,
      requestedAmount: safeAmount
    });
  }

  const updatedWallet = await WalletModel.updateBalances({ walletId: wallet.id, balanceDelta: safeAmount * -1 }, client);

  await WalletModel.addWalletEntry(
    {
      walletId: wallet.id,
      transactionId,
      entryType,
      amount: safeAmount,
      balanceAfter: updatedWallet.balance,
      note
    },
    client
  );

  return updatedWallet;
}

async function lockFunds({ userId, amount, transactionId = null, note = null }, client) {
  const safeAmount = roundMoney(amount);
  const wallet = await ensureWalletForUser(userId, env.defaultCurrency, client);
  const updatedWallet = await WalletModel.updateBalances({ walletId: wallet.id, lockedDelta: safeAmount }, client);

  await WalletModel.addWalletEntry(
    {
      walletId: wallet.id,
      transactionId,
      entryType: WALLET_ENTRY_TYPE.LOCK,
      amount: safeAmount,
      balanceAfter: updatedWallet.balance,
      note
    },
    client
  );

  return updatedWallet;
}

async function unlockFunds({ userId, amount, transactionId = null, note = null }, client) {
  const safeAmount = roundMoney(amount);
  const wallet = await getWalletOrThrow(userId, client, true);
  const unlockAmount = Math.min(wallet.locked_balance, safeAmount);

  const updatedWallet = await WalletModel.updateBalances({ walletId: wallet.id, lockedDelta: unlockAmount * -1 }, client);

  await WalletModel.addWalletEntry(
    {
      walletId: wallet.id,
      transactionId,
      entryType: WALLET_ENTRY_TYPE.UNLOCK,
      amount: unlockAmount,
      balanceAfter: updatedWallet.balance,
      note
    },
    client
  );

  return updatedWallet;
}

async function getWalletDashboard(userId) {
  const wallet = await ensureWalletForUser(userId, env.defaultCurrency);
  const recentTransactions = await WalletModel.listRecentForUser(userId, 15);

  return {
    wallet,
    recentTransactions
  };
}

async function withWalletTransaction(callback) {
  return db.withTransaction(callback);
}

module.exports = {
  ensureWalletForUser,
  getWalletDashboard,
  creditWallet,
  debitWallet,
  lockFunds,
  unlockFunds,
  withWalletTransaction
};
