const db = require("../config/db");

const detailedSelect = `
  SELECT
    t.*,
    b.status AS booking_status,
    b.user_id AS payer_user_id,
    b.provider_id,
    b.rent_amount,
    b.security_deposit,
    b.ride_amount,
    b.total_amount AS booking_total_amount,
    b.currency,
    b.start_at,
    b.end_at,
    l.title AS listing_title,
    payer.name AS payer_name,
    payer.email AS payer_email,
    payer.razorpay_fund_account_id AS payer_fund_account_id,
    provider.name AS provider_name,
    provider.email AS provider_email,
    provider.razorpay_fund_account_id AS provider_fund_account_id
  FROM transactions t
  JOIN bookings b ON b.id = t.booking_id
  JOIN listings l ON l.id = b.listing_id
  JOIN users payer ON payer.id = b.user_id
  JOIN users provider ON provider.id = b.provider_id
`;

async function appendStatusHistory({ transactionId, status, notes = null, changedBy = null }, client) {
  const result = await db.query(
    `
      INSERT INTO transaction_status_history (transaction_id, status, notes, changed_by)
      VALUES ($1, $2, $3, $4)
      RETURNING *
    `,
    [transactionId, status, notes, changedBy],
    client
  );

  return result.rows[0];
}

async function createTransaction(
  {
    userId,
    bookingId,
    amount,
    platformFee,
    netAmount,
    status = "PENDING",
    type,
    razorpayOrderId = null,
    razorpayPaymentId = null,
    escrowReleaseDate = null,
    disputeRaisedAt = null,
    idempotencyKey,
    metadata = {}
  },
  client
) {
  const result = await db.query(
    `
      INSERT INTO transactions (
        user_id,
        booking_id,
        amount,
        platform_fee,
        net_amount,
        status,
        type,
        razorpay_order_id,
        razorpay_payment_id,
        escrow_release_date,
        dispute_raised_at,
        idempotency_key,
        metadata
      )
      VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13::jsonb)
      RETURNING *
    `,
    [
      userId,
      bookingId,
      amount,
      platformFee,
      netAmount,
      status,
      type,
      razorpayOrderId,
      razorpayPaymentId,
      escrowReleaseDate,
      disputeRaisedAt,
      idempotencyKey,
      JSON.stringify(metadata)
    ],
    client
  );

  await appendStatusHistory(
    {
      transactionId: result.rows[0].id,
      status,
      notes: "Transaction created"
    },
    client
  );

  return result.rows[0];
}

async function findById(id, client) {
  const result = await db.query(`SELECT * FROM transactions WHERE id = $1 LIMIT 1`, [id], client);
  return result.rows[0] || null;
}

async function findByIdDetailed(id, client) {
  const result = await db.query(`${detailedSelect} WHERE t.id = $1 LIMIT 1`, [id], client);
  return result.rows[0] || null;
}

async function findByBookingId(bookingId, client) {
  const result = await db.query(`${detailedSelect} WHERE t.booking_id = $1 LIMIT 1`, [bookingId], client);
  return result.rows[0] || null;
}

async function findByRazorpayOrderId(orderId, client) {
  const result = await db.query(`${detailedSelect} WHERE t.razorpay_order_id = $1 LIMIT 1`, [orderId], client);
  return result.rows[0] || null;
}

async function findByRazorpayPaymentId(paymentId, client) {
  const result = await db.query(`${detailedSelect} WHERE t.razorpay_payment_id = $1 LIMIT 1`, [paymentId], client);
  return result.rows[0] || null;
}

async function updatePaymentReferences(
  { transactionId, razorpayOrderId = null, razorpayPaymentId = null, razorpayRefundId = null, metadata = null },
  client
) {
  const result = await db.query(
    `
      UPDATE transactions
      SET
        razorpay_order_id = COALESCE($2, razorpay_order_id),
        razorpay_payment_id = COALESCE($3, razorpay_payment_id),
        razorpay_refund_id = COALESCE($4, razorpay_refund_id),
        metadata = CASE
          WHEN $5::jsonb IS NULL THEN metadata
          ELSE metadata || $5::jsonb
        END,
        updated_at = NOW()
      WHERE id = $1
      RETURNING *
    `,
    [transactionId, razorpayOrderId, razorpayPaymentId, razorpayRefundId, metadata ? JSON.stringify(metadata) : null],
    client
  );

  return result.rows[0] || null;
}

async function setStatus({ transactionId, status, notes = null, changedBy = null, disputeRaisedAt }, client) {
  const values = [transactionId, status];
  const updates = ["status = $2", "updated_at = NOW()"];

  if (typeof disputeRaisedAt !== "undefined") {
    values.push(disputeRaisedAt);
    updates.push(`dispute_raised_at = $${values.length}`);
  }

  const result = await db.query(
    `
      UPDATE transactions
      SET ${updates.join(", ")}
      WHERE id = $1
      RETURNING *
    `,
    values,
    client
  );

  const transaction = result.rows[0] || null;

  if (transaction) {
    await appendStatusHistory({ transactionId, status, notes, changedBy }, client);
  }

  return transaction;
}

async function findHistory(transactionId, client) {
  const result = await db.query(
    `
      SELECT tsh.*, u.name AS changed_by_name
      FROM transaction_status_history tsh
      LEFT JOIN users u ON u.id = tsh.changed_by
      WHERE tsh.transaction_id = $1
      ORDER BY tsh.created_at ASC
    `,
    [transactionId],
    client
  );

  return result.rows;
}

async function findEscrowDueForRelease(limit = 100, client) {
  const result = await db.query(
    `
      ${detailedSelect}
      WHERE
        t.status = 'ESCROW'
        AND t.escrow_release_date <= NOW()
        AND t.dispute_raised_at IS NULL
      ORDER BY t.escrow_release_date ASC
      LIMIT $1
    `,
    [limit],
    client
  );

  return result.rows;
}

async function listAll(filters = {}, client) {
  const conditions = [];
  const values = [];
  let index = 1;

  if (filters.status) {
    conditions.push(`t.status = $${index}`);
    values.push(filters.status);
    index += 1;
  }

  if (filters.type) {
    conditions.push(`t.type = $${index}`);
    values.push(filters.type);
    index += 1;
  }

  if (filters.search) {
    conditions.push(
      `(payer.name ILIKE $${index} OR provider.name ILIKE $${index} OR l.title ILIKE $${index} OR t.id::text ILIKE $${index})`
    );
    values.push(`%${filters.search}%`);
    index += 1;
  }

  if (filters.onlyDisputed) {
    conditions.push(`t.status = 'DISPUTED'`);
  }

  const whereSql = conditions.length ? `WHERE ${conditions.join(" AND ")}` : "";
  const limit = Math.min(Number(filters.limit) || 50, 100);
  const offset = Math.max(Number(filters.offset) || 0, 0);

  const rowsResult = await db.query(
    `
      ${detailedSelect}
      ${whereSql}
      ORDER BY t.created_at DESC
      LIMIT $${index} OFFSET $${index + 1}
    `,
    [...values, limit, offset],
    client
  );

  const countResult = await db.query(
    `
      SELECT COUNT(*)::int AS total
      FROM transactions t
      JOIN bookings b ON b.id = t.booking_id
      JOIN listings l ON l.id = b.listing_id
      JOIN users payer ON payer.id = b.user_id
      JOIN users provider ON provider.id = b.provider_id
      ${whereSql}
    `,
    values,
    client
  );

  return {
    rows: rowsResult.rows,
    total: countResult.rows[0]?.total || 0
  };
}

async function getPlatformFeeSummary(client) {
  const result = await db.query(
    `
      SELECT
        COALESCE(SUM(platform_fee), 0) AS total_platform_fees,
        COUNT(*) FILTER (WHERE status = 'DISPUTED')::int AS disputed_transactions,
        COUNT(*) FILTER (WHERE status = 'COMPLETED')::int AS completed_transactions
      FROM transactions
    `,
    [],
    client
  );

  return result.rows[0];
}

module.exports = {
  createTransaction,
  findById,
  findByIdDetailed,
  findByBookingId,
  findByRazorpayOrderId,
  findByRazorpayPaymentId,
  updatePaymentReferences,
  setStatus,
  findHistory,
  findEscrowDueForRelease,
  listAll,
  getPlatformFeeSummary,
  appendStatusHistory
};
