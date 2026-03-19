const db = require("../config/db");

async function ensureWallet(userId, currency = "INR", client) {
  await db.query(
    `
      INSERT INTO wallets (user_id, currency)
      VALUES ($1, $2)
      ON CONFLICT (user_id) DO NOTHING
    `,
    [userId, currency],
    client
  );

  return findByUserId(userId, client);
}

async function findByUserId(userId, client) {
  const result = await db.query(`SELECT * FROM wallets WHERE user_id = $1 LIMIT 1`, [userId], client);
  return result.rows[0] || null;
}

async function findByUserIdForUpdate(userId, client) {
  const result = await db.query(
    `SELECT * FROM wallets WHERE user_id = $1 LIMIT 1 FOR UPDATE`,
    [userId],
    client
  );

  return result.rows[0] || null;
}

async function updateBalances({ walletId, balanceDelta = 0, lockedDelta = 0 }, client) {
  const result = await db.query(
    `
      UPDATE wallets
      SET
        balance = balance + $2,
        locked_balance = locked_balance + $3,
        updated_at = NOW()
      WHERE id = $1
      RETURNING *
    `,
    [walletId, balanceDelta, lockedDelta],
    client
  );

  return result.rows[0] || null;
}

async function addWalletEntry({ walletId, transactionId = null, entryType, amount, balanceAfter, note = null }, client) {
  const result = await db.query(
    `
      INSERT INTO wallet_transactions (wallet_id, transaction_id, entry_type, amount, balance_after, note)
      VALUES ($1, $2, $3, $4, $5, $6)
      RETURNING *
    `,
    [walletId, transactionId, entryType, amount, balanceAfter, note],
    client
  );

  return result.rows[0];
}

async function listRecentForUser(userId, limit = 10, client) {
  const result = await db.query(
    `
      SELECT
        wt.*,
        t.type AS transaction_type,
        t.status AS transaction_status,
        b.id AS booking_id,
        l.title AS listing_title
      FROM wallets w
      JOIN wallet_transactions wt ON wt.wallet_id = w.id
      LEFT JOIN transactions t ON t.id = wt.transaction_id
      LEFT JOIN bookings b ON b.id = t.booking_id
      LEFT JOIN listings l ON l.id = b.listing_id
      WHERE w.user_id = $1
      ORDER BY wt.created_at DESC
      LIMIT $2
    `,
    [userId, limit],
    client
  );

  return result.rows;
}

module.exports = {
  ensureWallet,
  findByUserId,
  findByUserIdForUpdate,
  updateBalances,
  addWalletEntry,
  listRecentForUser
};
