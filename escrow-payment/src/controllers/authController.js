const bcrypt = require("bcryptjs");
const jwt = require("jsonwebtoken");
const { z } = require("zod");
const env = require("../config/env");
const UserModel = require("../models/user");
const WalletService = require("../services/walletService");
const { success } = require("../utils/apiResponse");
const AppError = require("../utils/appError");
const asyncHandler = require("../utils/asyncHandler");
const { USER_ROLE } = require("../utils/constants");

const registerSchema = z.object({
  name: z.string().min(2).max(120),
  email: z.string().email(),
  password: z.string().min(8),
  phone: z.string().max(20).optional(),
  role: z.enum([USER_ROLE.USER, USER_ROLE.ADMIN]).optional()
});

const loginSchema = z.object({
  email: z.string().email(),
  password: z.string().min(8)
});

function issueToken(user) {
  return jwt.sign(
    {
      sub: user.id,
      email: user.email,
      role: user.role
    },
    env.jwtSecret,
    {
      expiresIn: env.jwtExpiresIn
    }
  );
}

const register = asyncHandler(async (req, res) => {
  const parsed = registerSchema.parse(req.body);
  const existingUser = await UserModel.findByEmail(parsed.email);

  if (existingUser) {
    throw new AppError("An account already exists with this email address.", 409);
  }

  const role =
    parsed.role === USER_ROLE.ADMIN && req.get("x-admin-bootstrap-secret") === env.adminBootstrapSecret
      ? USER_ROLE.ADMIN
      : USER_ROLE.USER;

  const passwordHash = await bcrypt.hash(parsed.password, 12);
  const user = await UserModel.createUser({
    name: parsed.name,
    email: parsed.email,
    phone: parsed.phone,
    passwordHash,
    role
  });

  const wallet = await WalletService.ensureWalletForUser(user.id);
  const token = issueToken(user);

  return success(res, {
    statusCode: 201,
    message: "User registered successfully.",
    data: {
      token,
      user: UserModel.sanitizeUser(user),
      wallet
    }
  });
});

const login = asyncHandler(async (req, res) => {
  const parsed = loginSchema.parse(req.body);
  const user = await UserModel.findByEmail(parsed.email);

  if (!user) {
    throw new AppError("Invalid email or password.", 401);
  }

  const isValid = await bcrypt.compare(parsed.password, user.password_hash);

  if (!isValid) {
    throw new AppError("Invalid email or password.", 401);
  }

  const token = issueToken(user);
  const wallet = await WalletService.ensureWalletForUser(user.id);

  return success(res, {
    message: "Login successful.",
    data: {
      token,
      user: UserModel.sanitizeUser(user),
      wallet
    }
  });
});

module.exports = {
  register,
  login
};
