function success(res, { statusCode = 200, message = "OK", data = null, meta = null } = {}) {
  return res.status(statusCode).json({
    success: true,
    message,
    data,
    meta,
    timestamp: new Date().toISOString()
  });
}

function failure(
  res,
  { statusCode = 500, message = "Internal server error", errors = null, meta = null } = {}
) {
  return res.status(statusCode).json({
    success: false,
    message,
    errors,
    meta,
    timestamp: new Date().toISOString()
  });
}

module.exports = {
  success,
  failure
};
