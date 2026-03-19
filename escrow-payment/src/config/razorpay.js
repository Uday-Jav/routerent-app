const axios = require("axios");
const Razorpay = require("razorpay");
const env = require("./env");
const AppError = require("../utils/appError");

let razorpayClient;
let razorpayXClient;

function getRazorpayClient() {
  if (!env.razorpay.keyId || !env.razorpay.keySecret) {
    throw new AppError("Razorpay credentials are not configured.", 500);
  }

  if (!razorpayClient) {
    razorpayClient = new Razorpay({
      key_id: env.razorpay.keyId,
      key_secret: env.razorpay.keySecret
    });
  }

  return razorpayClient;
}

function getRazorpayXClient() {
  if (!env.razorpayX.keyId || !env.razorpayX.keySecret || !env.razorpayX.accountNumber) {
    throw new AppError("RazorpayX credentials are not configured.", 500);
  }

  if (!razorpayXClient) {
    razorpayXClient = axios.create({
      baseURL: "https://api.razorpay.com/v1",
      auth: {
        username: env.razorpayX.keyId,
        password: env.razorpayX.keySecret
      },
      headers: {
        "X-Account-Number": env.razorpayX.accountNumber
      },
      timeout: 15000
    });
  }

  return razorpayXClient;
}

module.exports = {
  getRazorpayClient,
  getRazorpayXClient
};
