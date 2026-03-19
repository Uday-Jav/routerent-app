const cron = require("node-cron");
const env = require("../config/env");
const EscrowService = require("../services/escrowService");
const logger = require("../utils/logger");

function startAutoReleaseJob() {
  cron.schedule(env.autoReleaseCron, async () => {
    logger.info("Running escrow auto-release job");

    try {
      const results = await EscrowService.autoReleaseDueTransactions();
      logger.info({ results }, "Finished escrow auto-release job");
    } catch (error) {
      logger.error({ err: error }, "Escrow auto-release job failed");
    }
  });
}

module.exports = {
  startAutoReleaseJob
};
