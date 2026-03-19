const express = require("express");
const AdminController = require("../controllers/adminController");
const { authenticate, requireRole } = require("../middleware/auth");
const { enforceIdempotency } = require("../middleware/idempotency");
const { adminLimiter } = require("../middleware/rateLimiter");
const { USER_ROLE } = require("../utils/constants");

const router = express.Router();

router.use(authenticate, requireRole(USER_ROLE.ADMIN), adminLimiter);
router.post("/dispute/resolve/:transactionId", enforceIdempotency(), AdminController.resolveDispute);
router.get("/transactions", AdminController.listTransactions);

module.exports = router;
