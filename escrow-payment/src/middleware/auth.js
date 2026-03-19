const jwt = require("jsonwebtoken");
const env = require("../config/env");
const UserModel = require("../models/user");
const AppError = require("../utils/appError");
const asyncHandler = require("../utils/asyncHandler");

const authenticate = asyncHandler(async (req, res, next) => {
  const header = req.headers.authorization;

  if (!header || !header.startsWith("Bearer ")) {
    throw new AppError("Authorization token is required.", 401);
  }

  const token = header.replace("Bearer ", "");
  const decoded = jwt.verify(token, env.jwtSecret);
  const user = await UserModel.findById(decoded.sub);

  if (!user) {
    throw new AppError("Authenticated user no longer exists.", 401);
  }

  req.user = {
    id: user.id,
    email: user.email,
    role: user.role,
    name: user.name
  };

  next();
});

function requireRole(...roles) {
  return (req, res, next) => {
    if (!req.user || !roles.includes(req.user.role)) {
      return next(new AppError("You do not have permission to access this resource.", 403));
    }

    return next();
  };
}

module.exports = {
  authenticate,
  requireRole
};
