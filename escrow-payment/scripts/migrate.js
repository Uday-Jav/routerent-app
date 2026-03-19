const fs = require("fs");
const path = require("path");
const { pool } = require("../src/config/db");

async function runMigrations() {
  const migrationDir = path.resolve(__dirname, "../migrations");
  const files = fs
    .readdirSync(migrationDir)
    .filter((file) => file.endsWith(".sql"))
    .sort();

  for (const file of files) {
    const sql = fs.readFileSync(path.join(migrationDir, file), "utf8");
    process.stdout.write(`Running migration ${file}...\n`);
    await pool.query(sql);
  }

  process.stdout.write("All migrations applied successfully.\n");
}

runMigrations()
  .catch((error) => {
    process.stderr.write(`Migration failed: ${error.message}\n`);
    process.exitCode = 1;
  })
  .finally(async () => {
    await pool.end();
  });
