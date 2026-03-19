const db = require("../config/db");

function sanitizeUser(user) {
  if (!user) {
    return null;
  }

  const { password_hash, ...safeUser } = user;
  return safeUser;
}

async function createUser(
  { name, email, phone = null, passwordHash, role = "USER", razorpayContactId = null, razorpayFundAccountId = null },
  client
) {
  const result = await db.query(
    `
      INSERT INTO users (name, email, phone, password_hash, role, razorpay_contact_id, razorpay_fund_account_id)
      VALUES ($1, $2, $3, $4, $5, $6, $7)
      RETURNING *
    `,
    [name, email.toLowerCase(), phone, passwordHash, role, razorpayContactId, razorpayFundAccountId],
    client
  );

  return result.rows[0];
}

async function findByEmail(email, client) {
  const result = await db.query(`SELECT * FROM users WHERE email = $1 LIMIT 1`, [email.toLowerCase()], client);
  return result.rows[0] || null;
}

async function findById(id, client) {
  const result = await db.query(`SELECT * FROM users WHERE id = $1 LIMIT 1`, [id], client);
  return result.rows[0] || null;
}

async function updateFundingDetails(userId, { razorpayContactId, razorpayFundAccountId }, client) {
  const result = await db.query(
    `
      UPDATE users
      SET
        razorpay_contact_id = COALESCE($2, razorpay_contact_id),
        razorpay_fund_account_id = COALESCE($3, razorpay_fund_account_id),
        updated_at = NOW()
      WHERE id = $1
      RETURNING *
    `,
    [userId, razorpayContactId || null, razorpayFundAccountId || null],
    client
  );

  return result.rows[0] || null;
}

module.exports = {
  sanitizeUser,
  createUser,
  findByEmail,
  findById,
  updateFundingDetails
};
