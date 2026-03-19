const express = require("express");
const WalletController = require("../controllers/walletController");
const { authenticate } = require("../middleware/auth");
const { enforceIdempotency } = require("../middleware/idempotency");

const router = express.Router();

router.use(authenticate);
router.get("/balance", WalletController.getBalance);
router.post("/withdraw", enforceIdempotency(), WalletController.withdraw);

module.exports = router;
