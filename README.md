# ShareRent — Rental & Route-Sharing Platform

A production-ready **Android application** (Java + MVVM) backed by a **Spring Boot REST API** with **PostgreSQL**, enabling users to rent personal assets and share vehicle routes safely.

---

## 🏗️ Project Structure

```
rental.app/
├── backend/          ← Spring Boot backend (Maven)
└── android/          ← Android native app (Gradle)
```

---

## 🚀 Quick Start

### Prerequisites
| Tool | Version |
|------|---------|
| Java | 17+ |
| Maven | 3.9+ |
| PostgreSQL | 15+ |
| Redis | 7+ |
| Android Studio | Hedgehog+ |
| Node (optional) | For admin UI |

### 1. Database Setup (PostgreSQL)
```sql
CREATE DATABASE sharerent;
CREATE USER sharerent_user WITH PASSWORD 'sharerent_pass';
GRANT ALL PRIVILEGES ON DATABASE sharerent TO sharerent_user;
```

### 2. Redis (for OTP caching)
```bash
# Windows: download from https://redis.io/download
# Or via WSL:
redis-server
```

### 3. Backend — Spring Boot
```bash
cd rental.app/backend

# Copy config and set your keys
cp src/main/resources/application.yml .env.yml

# Run (Flyway auto-runs DB migrations on first start)
mvn spring-boot:run
```

**Environment variables to set** (or update `application.yml`):
| Variable | Description |
|---------|-------------|
| `DB_USERNAME` | PostgreSQL user |
| `DB_PASSWORD` | PostgreSQL password |
| `JWT_SECRET` | 256-bit secret key |
| `RAZORPAY_KEY_ID` | Razorpay test key |
| `RAZORPAY_KEY_SECRET` | Razorpay secret |
| `TWILIO_ACCOUNT_SID` | Twilio for SMS OTP |
| `TWILIO_AUTH_TOKEN` | Twilio auth token |
| `TWILIO_FROM_NUMBER` | Your Twilio number |
| `AWS_ACCESS_KEY` | S3 image upload |
| `AWS_SECRET_KEY` | S3 secret |
| `AWS_S3_BUCKET` | S3 bucket name |
| `FIREBASE_SERVICE_ACCOUNT_PATH` | Path to google-services JSON |

> **Dev mode**: If Twilio keys are placeholders, OTPs are logged to console instead of sent via SMS.

### 4. Android App
```bash
cd rental.app/android

# Open in Android Studio → Sync Gradle → Run
```

Edit `app/build.gradle` → `defaultConfig`:
```groovy
buildConfigField "String", "BASE_URL", '"http://10.0.2.2:8080"'
buildConfigField "String", "RAZORPAY_KEY_ID", '"rzp_test_YOURKEY"'
buildConfigField "String", "GOOGLE_MAPS_KEY", '"YOUR_MAPS_API_KEY"'
```

---

## 🔑 Key API Endpoints

| Method | Endpoint | Description |
|--------|---------|-------------|
| POST | `/api/v1/auth/otp/send` | Send OTP to phone |
| POST | `/api/v1/auth/otp/verify` | Verify OTP → JWT tokens |
| POST | `/api/v1/auth/refresh` | Refresh access token |
| GET  | `/api/v1/items` | Browse rental items |
| GET  | `/api/v1/items/nearby?lat=&lng=` | Nearby items |
| POST | `/api/v1/items` | Upload new listing (multipart) |
| GET  | `/api/v1/trips/search?originLat=&destLat=` | Find matching trips |
| POST | `/api/v1/trips` | Offer a trip as driver |
| POST | `/api/v1/bookings` | Request booking |
| POST | `/api/v1/bookings/{id}/approve` | Owner approves |
| POST | `/api/v1/payments/verify` | Verify Razorpay payment |
| POST | `/api/v1/payments/webhook` | Razorpay server webhook |
| GET  | `/api/v1/admin/dashboard` | Admin stats (ADMIN role) |

---

## 🔒 Security Layers

### Backend
| Layer | Implementation |
|-------|---------------|
| Password hashing | BCrypt (strength 12) |
| JWT | HMAC-SHA256, 15-min access / 7-day refresh |
| Data encryption | AES-256-GCM (`AesEncryptionUtil`) |
| Rate limiting | Bucket4j — 10 req/min (auth), 100 req/min (API) |
| Brute force | Account lock after 5 failed OTP attempts (30 min) |
| Payment security | Razorpay HMAC-SHA256 signature verification |
| Admin access | Spring `@PreAuthorize("hasRole('ADMIN')")` |

### Android
| Layer | Implementation |
|-------|---------------|
| Token storage | `EncryptedSharedPreferences` (AES-256-GCM) |
| Network | OkHttp `CertificatePinner` (SHA-256 pins) |
| Root detection | RootBeer + manual su binary check |
| Emulator detection | Build fingerprint heuristics |
| Tamper detection | APK signature hash verification |
| Screenshot blocking | `FLAG_SECURE` on Wallet + Chat screens |
| Session timeout | 15-min inactivity auto-logout |

---

## 🗃️ Database Schema (7 Flyway Migrations)

| Migration | Tables |
|-----------|--------|
| V1 | `users` |
| V2 | `items`, `item_photos` |
| V3 | `bookings` |
| V4 | `trips` |
| V5 | `payments`, `reviews` |
| V6 | `chat_messages`, `verifications` |
| V7 | `trip_bookings`, `fraud_flags`, `location_snapshots` |

---

## 📱 Android Screens

| Screen | Features |
|--------|---------|
| Splash | Root/emulator/tamper check, session routing |
| Login | Two-step OTP (phone → 6-digit code) |
| Home | Category grid, nearby items with shimmer, FAB for trip offering |
| Marketplace | Paginated list, geo-filter, item detail |
| Route Share | Google Maps, origin/destination search, trip results |
| Bookings | Renter/Owner tabs, approve/reject/pickup OTP/complete actions |
| Chat | AES-256 encrypted, FLAG_SECURE |
| Wallet | Razorpay+UPI checkout, FLAG_SECURE |
| Admin | Dashboard stats, approval queue, user management |

---

## 🤖 Fraud Detection

Scheduled every 30 minutes via `FraudDetectionService`:
- **Booking velocity**: >5 bookings/hour → MEDIUM flag
- **Cancellation rate**: >80% cancelled → HIGH flag
- Flags stored in `fraud_flags` table, reviewable via Admin panel

---

## 📦 Tech Stack

| Layer | Technology |
|-------|-----------|
| Android | Java, MVVM, Navigation Component |
| Networking | Retrofit 2 + OkHttp 4 |
| Local DB | Room (SQLite) |
| Backend | Spring Boot 3.2 |
| Auth | Spring Security + JWT (jjwt 0.12) |
| DB | PostgreSQL 15 + Flyway |
| Cache/OTP | Redis |
| Payments | Razorpay Java SDK |
| SMS | Twilio |
| Push | Firebase Cloud Messaging (FCM) |
| Images | AWS S3 |
| Maps | Google Maps SDK |
| Fraud | Spring @Scheduled heuristics |
