const db = require("../config/db");

async function findById(id, client) {
  const result = await db.query(`SELECT * FROM listings WHERE id = $1 LIMIT 1`, [id], client);
  return result.rows[0] || null;
}

async function createListing(
  { ownerId, type, title, description = null, basePrice, securityDeposit = 0, metadata = {} },
  client
) {
  const result = await db.query(
    `
      INSERT INTO listings (owner_id, type, title, description, base_price, security_deposit, metadata)
      VALUES ($1, $2, $3, $4, $5, $6, $7::jsonb)
      RETURNING *
    `,
    [ownerId, type, title, description, basePrice, securityDeposit, JSON.stringify(metadata)],
    client
  );

  return result.rows[0];
}

module.exports = {
  findById,
  createListing
};
