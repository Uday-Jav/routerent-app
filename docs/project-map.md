# Project Map

## Repository Layout

```text
rental.app/
|- android/   Android client
|- backend/   Spring Boot API
|- admin/     Static admin-facing utilities
`- docs/      Architecture and product notes
```

## Android

Path: `android/app/src/main/java/com/sharerent/`

Main areas:

- `ui/auth/`: splash, login, and password recovery entry points
- `ui/home/`: marketplace home, browsing, listing creation, and item detail
- `ui/booking/`: booking lifecycle, pickup verification, and completion
- `ui/routeshare/`: trip creation, trip search, maps, and ride clustering surfaces
- `ui/profile/`: profile editing, verification access, and account settings
- `ui/verification/`: college email OTP and KYC upload flow
- `ui/admin/`: admin dashboard and ad template UI inside the app
- `data/remote/`: Retrofit contracts and API client configuration
- `data/repository/`: request orchestration and session persistence helpers
- `data/local/`: Room entities and DAOs
- `util/`: session, analytics, network, permissions, and upload helpers

How Android talks to the backend:

- `ApiClient` builds Retrofit with auth headers, refresh-token retry, and certificate pinning
- `ShareRentApi` defines endpoint contracts
- feature screens call repositories or API services directly depending on the area
- `SessionManager` stores access token, refresh token, device id, and user session details

Launch-critical auth screens:

- `ui/auth/LoginActivity.java`: direct login/register with forgot-password OTP
- `ui/profile/ProfileFragment.java`: profile edits and password change entry point
- `ui/verification/VerificationFragment.java`: college email OTP plus KYC submission

## Backend

Path: `backend/src/main/java/com/sharerent/`

Main areas:

- `auth/`: JWT auth, direct registration/login, OTP handling, verification, and session management
- `config/`: security, filters, data source, Flyway, CORS, and infrastructure configuration
- `marketplace/`: rental item CRUD, upload, and recommendation services
- `booking/`: booking creation, approval, completion, and agreement handling
- `routeshare/`: trips, trip requests, booking, matching, and clustering
- `payment/`: Razorpay order creation and payment verification
- `wallet/`: wallet balances and transaction history
- `chat/`: chat rooms, messages, realtime gateways, and socket config
- `notification/`: push and in-app notification delivery
- `trust/`, `fraud/`, `audit/`: safety, scoring, anomaly detection, and audit logging
- `ads/`, `admin/`: admin moderation and ad template APIs
- `user/`, `campus/`, `review/`, `delivery/`, `dispute/`: supporting domains

Important backend entry points:

- `auth/AuthController.java`: login, registration, refresh, logout, and forgot-password flows
- `auth/VerificationController.java`: college verification and legacy verification endpoints
- `config/SecurityConfig.java`: route protection and auth wiring
- `src/main/resources/application.yml`: environment-driven configuration and feature flags
- `src/main/resources/db/migration/`: schema and production migration history

## Admin

Path: `admin/ads/`

Files:

- `create.html`: single-page ad editor shell
- `app.js`: form state, validation, submission, and preview syncing
- `style.css`: page styling, responsive layout, and toast/loader visuals
- `components/PreviewCard.js`: safe live preview rendering
- `components/Toast.js`: transient status messaging

How it connects:

- submits to `POST /api/v1/admin/ads`
- expects an admin bearer token in `localStorage.auth_token`
- can target a custom backend with `localStorage.admin_api_base_url`

## Docs

Path: `docs/`

Purpose:

- stores feature design notes for clustering, pricing, trust, demand matching, and chat UX
- acts as the architecture reference area for future product work

## Runtime Connections

```text
Android app
  -> Retrofit / OkHttp client
  -> Spring Boot backend
  -> PostgreSQL / Redis / external services

Admin ads page
  -> Spring Boot admin ads endpoints
  -> ad templates stored and served by backend
  -> rendered back into Android/admin surfaces as promotional content
```

## Recent Production-Readiness Improvements

- login and signup use direct email/password flow instead of auth OTP
- forgot-password and college verification remain OTP-protected
- Android auth UI was simplified to match the backend flow
- verification and password reset OTP validation now consistently expect 7-digit codes
- admin ad creator now has stronger client-side validation, loader styling, and safer API targeting
