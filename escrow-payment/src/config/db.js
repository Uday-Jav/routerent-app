const { Pool, types } = require("pg");
const env = require("./env");
const logger = require("../utils/logger");

types.setTypeParser(1700, (value) => (value === null ? null : Number(value)));

const pool = new Pool(
  env.databaseUrl
    ? {
        connectionString: env.databaseUrl,
        ssl: env.db.ssl ? { rejectUnauthorized: false } : false
      }
    : {
        host: env.db.host,
        port: env.db.port,
        database: env.db.name,
        user: env.db.user,
        password: env.db.password,
        ssl: env.db.ssl ? { rejectUnauthorized: false } : false
      }
);

pool.on("error", (error) => {
  logger.error({ err: error }, "Unexpected PostgreSQL pool error");
});

async function query(text, params = [], client) {
  const executor = client || pool;
  return executor.query(text, params);
}

async function withTransaction(callback) {
  const client = await pool.connect();

  try {
    await client.query("BEGIN");
    const result = await callback(client);
    await client.query("COMMIT");
    return result;
  } catch (error) {
    await client.query("ROLLBACK");
    throw error;
  } finally {
    client.release();
  }
}

async function healthCheck() {
  await pool.query("SELECT 1");
}

module.exports = {
  pool,
  query,
  withTransaction,
  healthCheck
};
