# Escrow Payment

Standalone Node.js + PostgreSQL + Razorpay escrow module with a React/Tailwind dashboard prototype.

## Run

```bash
npm install
npm run migrate
npm run dev
```

API only:

```bash
npm start
```

UI build:

```bash
npm run build:ui
```

Tests:

```bash
npm test
```

## Environment

Copy `.env.example` to `.env` and set:

- PostgreSQL credentials
- `JWT_SECRET`
- Razorpay + RazorpayX keys
- `RAZORPAY_WEBHOOK_SECRET`

For local UI/API demos without live Razorpay, keep `ALLOW_MOCK_RAZORPAY=true`.
