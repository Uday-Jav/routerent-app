# Routerent

Routerent is a student-focused rental and route-sharing platform with:

- `android/`: native Android client in Java with MVVM
- `backend/`: Spring Boot REST API with PostgreSQL and Flyway
- `admin/`: lightweight ad-creation UI for admin promotion cards
- `docs/`: system design notes and product architecture references

The current auth flow is:

- login with email + password
- register with full name + email + password
- use OTP only for forgot-password and verification flows

## Quick Start

### Backend

Requirements:

- Java 17+
- PostgreSQL
- Redis

Run locally:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Important environment variables:

- `SPRING_DATASOURCE_URL`
- `SPRING_DATASOURCE_USERNAME`
- `SPRING_DATASOURCE_PASSWORD`
- `JWT_SECRET`
- `AES_ENCRYPTION_KEY`
- `RAZORPAY_KEY_ID`
- `RAZORPAY_KEY_SECRET`
- `MAIL_USERNAME`
- `MAIL_PASSWORD`
- `FIREBASE_SERVICE_ACCOUNT_JSON` or `FIREBASE_SERVICE_ACCOUNT_PATH`

Notes:

- `app.auth.otp-enabled` is disabled by default for login/register
- forgot-password and verification OTP flows remain enabled
- Flyway migrations run on startup

### Android

Requirements:

- Android Studio Hedgehog or newer
- Android SDK configured in `android/local.properties`
- `android/secrets.properties` created from `android/secrets.properties.example`
- `android/keystore.properties` created from `android/keystore.properties.example` for signed release builds

Build debug APK:

```powershell
cd android
.\gradlew.bat app:assembleDebug -PbackendTarget=render
```

Backend targets:

- default debug target: local emulator/dev setup
- `-PbackendTarget=render`: hosted backend for real-device testing

Signed release APK:

```powershell
cd android
.\gradlew.bat app:assembleRelease -PbackendTarget=render
```

Notes:

- keep `android/secrets.properties`, `android/keystore.properties`, and `android/keystore/*.jks` local only
- the signed APK is generated at `android/app/build/outputs/apk/release/app-release.apk`

### Admin Ad Creator

The admin ad UI is a static page under `admin/ads/`.

If you open it outside the backend origin, set these browser values first:

- `localStorage.auth_token`: admin bearer token
- `localStorage.admin_api_base_url`: backend base URL such as `https://your-api-host`

## Key Flows

- Auth: direct email/password login and signup
- Recovery: forgot-password OTP send and reset
- Verification: college email OTP plus Aadhaar/selfie KYC
- Marketplace: list, browse, book, and review rental items
- Route Share: create trips, search routes, cluster rides, and manage trip requests
- Wallet and Payments: create orders, verify payments, and review wallet history
- Admin: moderation, KYC review, fraud review, and ad template publishing

## Project Map

See [docs/project-map.md](docs/project-map.md) for the folder map, module responsibilities, and how the app surfaces connect.

## Verification Commands

Commands used during the latest production-readiness pass:

```powershell
cd backend
.\mvnw.cmd -q "-Dtest=AuthServiceRegisterTest,AuthServiceFirebaseLoginTest,OtpServiceTest,EmailServiceTest" test
.\mvnw.cmd -q -DskipTests compile

cd ..\android
.\gradlew.bat app:assembleDebug -PbackendTarget=render
```
