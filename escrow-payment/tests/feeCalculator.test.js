const test = require("node:test");
const assert = require("node:assert/strict");
const {
  calculateRentalBreakdown,
  calculateRideBreakdown,
  calculateBookingBreakdown,
  toPaise,
  fromPaise
} = require("../src/utils/feeCalculator");

test("calculateRentalBreakdown computes totals, fee, and net payout", () => {
  const result = calculateRentalBreakdown(1500, 500);

  assert.equal(result.totalAmount, 2000);
  assert.equal(result.platformFee, 45);
  assert.equal(result.netAmount, 1455);
  assert.equal(result.securityDeposit, 500);
});

test("calculateRideBreakdown extracts the embedded ride platform fee", () => {
  const result = calculateRideBreakdown(420);

  assert.equal(result.totalAmount, 420);
  assert.equal(result.platformFee, 8.4);
  assert.equal(result.netAmount, 411.6);
});

test("calculateBookingBreakdown adapts to booking type", () => {
  const rental = calculateBookingBreakdown({
    type: "RENTAL",
    rent_amount: 900,
    security_deposit: 250
  });
  const ride = calculateBookingBreakdown({
    type: "RIDE",
    ride_amount: 160,
    total_amount: 160
  });

  assert.equal(rental.totalAmount, 1150);
  assert.equal(ride.platformFee, 3.2);
});

test("paise helpers round-trip INR safely", () => {
  assert.equal(toPaise(199.99), 19999);
  assert.equal(fromPaise(19999), 199.99);
});
