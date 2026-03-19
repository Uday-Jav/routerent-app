const db = require("../config/db");

const detailedSelect = `
  SELECT
    b.*,
    l.title AS listing_title,
    l.base_price AS listing_base_price,
    l.security_deposit AS listing_security_deposit,
    l.metadata AS listing_metadata,
    payer.name AS payer_name,
    payer.email AS payer_email,
    payer.razorpay_fund_account_id AS payer_fund_account_id,
    provider.name AS provider_name,
    provider.email AS provider_email,
    provider.razorpay_fund_account_id AS provider_fund_account_id
  FROM bookings b
  JOIN listings l ON l.id = b.listing_id
  JOIN users payer ON payer.id = b.user_id
  JOIN users provider ON provider.id = b.provider_id
`;

async function createBooking(
  {
    listingId,
    userId,
    providerId,
    type,
    rentAmount = 0,
    securityDeposit = 0,
    rideAmount = 0,
    totalAmount,
    currency = "INR",
    status = "PENDING",
    startAt = null,
    endAt = null,
    metadata = {}
  },
  client
) {
  const result = await db.query(
    `
      INSERT INTO bookings (
        listing_id,
        user_id,
        provider_id,
        type,
        rent_amount,
        security_deposit,
        ride_amount,
        total_amount,
        currency,
        status,
        start_at,
        end_at,
        metadata
      )
      VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13::jsonb)
      RETURNING *
    `,
    [
      listingId,
      userId,
      providerId,
      type,
      rentAmount,
      securityDeposit,
      rideAmount,
      totalAmount,
      currency,
      status,
      startAt,
      endAt,
      JSON.stringify(metadata)
    ],
    client
  );

  return result.rows[0];
}

async function findById(id, client) {
  const result = await db.query(`SELECT * FROM bookings WHERE id = $1 LIMIT 1`, [id], client);
  return result.rows[0] || null;
}

async function findByIdDetailed(id, client) {
  const result = await db.query(`${detailedSelect} WHERE b.id = $1 LIMIT 1`, [id], client);
  return result.rows[0] || null;
}

async function updateStatus(id, status, client) {
  const result = await db.query(
    `
      UPDATE bookings
      SET status = $2, updated_at = NOW()
      WHERE id = $1
      RETURNING *
    `,
    [id, status],
    client
  );

  return result.rows[0] || null;
}

module.exports = {
  createBooking,
  findById,
  findByIdDetailed,
  updateStatus
};
