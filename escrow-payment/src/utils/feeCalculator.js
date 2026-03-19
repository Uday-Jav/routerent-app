const env = require("../config/env");
const { TRANSACTION_TYPE } = require("./constants");

function roundMoney(value) {
  return Number(Number(value).toFixed(2));
}

function assertPositiveAmount(value, label) {
  const amount = Number(value);

  if (!Number.isFinite(amount) || amount < 0) {
    throw new Error(`${label} must be a valid non-negative amount.`);
  }

  return roundMoney(amount);
}

function calculateRentalBreakdown(rentAmount, securityDeposit) {
  const rent = assertPositiveAmount(rentAmount, "Rent amount");
  const deposit = assertPositiveAmount(securityDeposit, "Security deposit");
  const platformFee = roundMoney((rent * env.platformFees.rental) / 100);
  const totalAmount = roundMoney(rent + deposit);
  const netAmount = roundMoney(rent - platformFee);

  return {
    type: TRANSACTION_TYPE.RENTAL,
    rentAmount: rent,
    securityDeposit: deposit,
    totalAmount,
    platformFee,
    netAmount
  };
}

function calculateRideBreakdown(totalAmount) {
  const total = assertPositiveAmount(totalAmount, "Ride amount");
  const platformFee = roundMoney((total * env.platformFees.ride) / 100);
  const netAmount = roundMoney(total - platformFee);

  return {
    type: TRANSACTION_TYPE.RIDE,
    totalAmount: total,
    platformFee,
    netAmount
  };
}

function calculateBookingBreakdown(booking) {
  if (booking.type === TRANSACTION_TYPE.RENTAL) {
    return calculateRentalBreakdown(
      booking.rent_amount || booking.listing_base_price || 0,
      booking.security_deposit || booking.listing_security_deposit || 0
    );
  }

  return calculateRideBreakdown(booking.ride_amount || booking.total_amount || booking.listing_base_price || 0);
}

function toPaise(amount) {
  return Math.round(assertPositiveAmount(amount, "Amount") * 100);
}

function fromPaise(amount) {
  return roundMoney(Number(amount) / 100);
}

module.exports = {
  roundMoney,
  assertPositiveAmount,
  calculateRentalBreakdown,
  calculateRideBreakdown,
  calculateBookingBreakdown,
  toPaise,
  fromPaise
};
