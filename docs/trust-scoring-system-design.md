# Trust Scoring System Design

## Goal

Build a dynamic trust scoring system for the student rental and ride-sharing platform that:

- assigns every user a continuously updated trust score
- increases visibility and booking priority for reliable students
- reduces fraud, abuse, and unsafe interactions
- stays transparent enough to feel fair without exposing easy gaming rules

This design is written to fit the current ShareRent backend, which already contains:

- `User.trustScore` and `User.trustLevel`
- `User.successfulRentals`, `User.rating`, `User.ratingCount`
- phone, email, and KYC verification fields on `User`
- fraud signals via `fraudScore`, `isSuspicious`, `FraudFlag`, `FraudDetectionService`, and `AuthFraudDetectionService`
- review submission through `ReviewService`
- route matching and ride-cluster logic that can use trust as a ranking signal

## What the system should do

The trust system should:

- score users from `0` to `100`
- update the score whenever meaningful behavior changes
- derive a small number of policy bands from the score
- expose a user-friendly breakdown of why a score is strong or weak
- avoid letting a single metric dominate the score forever

## Design principles

### 1. Dynamic, not static

Trust should move over time as users complete bookings, cancel, receive reviews, verify identity, or trigger fraud signals.

### 2. Explainable

Students should understand broad reasons such as:

- completed bookings improved trust
- repeated cancellations lowered trust
- identity verification increased trust
- unresolved fraud flags reduced trust

### 3. Hard to manipulate

The platform should not reveal exact scoring thresholds for every action, and it should apply:

- diminishing returns
- minimum sample sizes
- review credibility checks
- repeated-counterparty caps
- severity-based fraud penalties

### 4. Policy-safe

The trust score should help rank users, but high-risk cases should still be blocked by hard rules such as active fraud flags, unresolved identity review, or severe abuse history.

## Recommended trust model

Use two related values:

### 1. `trustScore` as the continuous score

- range: `0` to `100`
- purpose: ranking, matching priority, listing visibility, approval recommendations

### 2. `trustLevel` as the discrete policy band

Keep the existing `trustLevel` field, but derive it from the richer score and hard safety checks.

Recommended bands:

- `Level 0` -> restricted or new users
- `Level 1` -> basic trusted access
- `Level 2` -> established users with reliable history
- `Level 3` -> highly trusted users with strong consistency and no major risk signals

This keeps ranking flexible while preserving simple product rules.

## Core scoring factors

The score should be built from weighted factor groups instead of raw counters.

### 1. Successful bookings and completions

Positive signal:

- number of completed rentals
- number of completed rides
- on-time completion rate
- successful handover evidence

Recommended behavior:

- increase score steadily for early completions
- apply diminishing returns after the first 10 to 20 completions
- give more value to recent completions than very old history

Example contribution:

```text
completionScore = min(20, 6 * log1p(successfulBookings))
```

### 2. Cancellation rate

Negative signal:

- user-initiated cancellations
- late cancellations
- no-show behavior

Recommended behavior:

- ignore tiny samples
- penalize late cancellations more than early cancellations
- separate unavoidable platform or owner-side cancellations from user fault

Example contribution:

```text
cancellationPenalty =
    0                       if totalBookings < 5
    5                       if cancellationRate is mild
    10 to 20                if rate is repeatedly high
    extra penalty           for no-shows or last-minute dropouts
```

### 3. Ratings and reviews

Positive and negative signal:

- average rating
- rating count
- review recency
- review credibility

Recommended behavior:

- do not overreact to one rating
- require a minimum review count before large boosts apply
- reduce the value of reviews from repeated counterparties
- discount suspicious review clusters

Example contribution:

```text
reviewScore =
    ratingConfidence *
    normalize(averageRating, 1.0, 5.0) *
    15
```

Where:

- `ratingConfidence` grows with review count
- recent reviews can carry slightly more weight

### 4. Verification status

Positive signal:

- OTP phone verification
- college email verification
- identity or KYC verification
- verified badge eligibility

Recommended behavior:

- award clear but bounded points
- keep identity verification meaningful
- do not let verification alone create a top trust score

Suggested contribution:

- phone verified: small boost
- email verified: moderate boost
- KYC or identity verified: larger boost
- verified badge: display effect plus small trust bonus

### 5. Fraud detection signals

Strong negative signal:

- rising `fraudScore`
- unresolved `FraudFlag`
- suspicious device sharing
- geo anomalies
- rapid OTP abuse
- fake booking patterns

Recommended behavior:

- fraud penalties should be stronger than ordinary behavior penalties
- active severe flags should cap the maximum achievable score
- some fraud states should override ranking entirely

Example contribution:

```text
fraudPenalty =
    min(35, fraudScoreWeighted + unresolvedFlagPenalty)
```

If a user is actively suspicious or has unresolved high-severity flags, do not rely only on the numeric score. Apply hard restrictions.

## Recommended scoring formula

Start with a deterministic score before any ML layer.

```text
trustScore =
    baseScore
    + completionScore
    + reviewScore
    + verificationScore
    - cancellationPenalty
    - fraudPenalty
    - abusePenalty
```

Recommended starting bounds:

- `baseScore = 50`
- clamp final score to `0..100`

Recommended factor caps:

- completion: `+20`
- reviews: `+15`
- verification: `+15`
- cancellation: `-20`
- fraud and abuse: `-35`

This keeps the system balanced:

- reliable long-term behavior matters
- verification matters
- abuse and fraud matter a lot
- one metric cannot fully dominate the score

## Trust bands and product behavior

### Level 0: Restricted

Typical score:

- `0` to `39`

Behavior:

- lower search visibility
- owner approval required for more actions
- reduced ride-matching priority
- lower rental value limits
- extra verification prompts

### Level 1: Basic trust

Typical score:

- `40` to `59`

Behavior:

- normal marketplace participation
- standard ride matching
- visible trust summary but no premium priority

### Level 2: Established

Typical score:

- `60` to `79`

Behavior:

- better listing rank
- higher priority in ride grouping tie-breaks
- faster booking recommendations
- higher booking limits

### Level 3: Highly trusted

Typical score:

- `80` to `100`

Behavior:

- strong listing visibility
- highest priority among otherwise similar candidates
- lighter approval friction
- stronger trusted badge messaging

### Hard overrides

The system should override normal bands when:

- `isSuspicious = true`
- unresolved `HIGH` severity fraud flags exist
- identity verification is rejected
- repeated safety complaints are under review

In those states, a user may be temporarily treated as restricted even if the computed score is otherwise strong.

## Continuous update model

Trust should be recomputed on events, not only on schedules.

### Real-time update triggers

Recalculate trust when any of these happen:

- booking created
- booking approved
- booking completed
- booking cancelled
- ride request matched
- ride request cancelled
- review submitted
- OTP verified
- email verified
- KYC status changed
- fraud signal added
- fraud flag resolved

### Scheduled refresh

Also run a periodic recalculation job, for example every hour, to:

- catch missed events
- apply time decay
- rebuild derived rates such as 30-day cancellation rate
- clear stale caches

## Use cases in the platform

## 1. Prioritize high-trust users in ride matching

Trust should not replace route similarity. It should rerank feasible matches.

Recommended flow:

1. filter riders by route and time similarity
2. form candidate clusters
3. use trust as a secondary tie-breaker inside feasible groups

Example:

```text
matchingPriority =
    0.85 * routeCompatibility +
    0.15 * normalizedTrustScore
```

This helps prefer reliable riders without breaking route quality.

## 2. Show trusted users higher in listings

When sorting marketplace results, use trust as one component alongside:

- distance
- item relevance
- response reliability
- price competitiveness

Example:

```text
listingRank =
    0.40 * relevance +
    0.20 * proximity +
    0.15 * ownerTrust +
    0.15 * itemRating +
    0.10 * responseSpeed
```

### 3. Reduce fraud and improve safety

Trust should affect operational rules such as:

- whether instant booking is allowed
- whether manual owner approval is required
- deposit or hold recommendations
- whether a user can create high-value listings
- whether extra support review is triggered

## Transparency without making the system easy to game

The platform should show factor categories, not exact point tables.

### Show to users

- current trust band
- current score range or rounded score
- positive reasons:
  - completed bookings
  - good reviews
  - verified identity
- negative reasons:
  - frequent cancellations
  - unresolved safety review
  - low review confidence

### Do not show

- exact fraud thresholds
- exact abuse detection thresholds
- full weighting table
- the precise point value of each event

### Recommended explanation format

```text
Trust Score: 74
Why it is strong:
- verified college identity
- 12 successful bookings
- strong recent ratings

What is holding it back:
- two recent cancellations
```

This is transparent enough to feel fair while still protecting the system.

## Anti-manipulation rules

### 1. Diminishing returns

The jump from `0` to `5` successful bookings should matter more than the jump from `50` to `55`.

### 2. Counterparty caps

Repeated transactions between the same two users should contribute less after a threshold.

### 3. Review credibility weighting

Reduce review impact when:

- the same counterparty reviews too often
- accounts are newly created and interacting only with each other
- fraud signals exist on either side

### 4. Late-cancellation severity

Penalize late cancellations and no-shows more than early cancellations.

### 5. Time decay

Very old good behavior should help less than recent good behavior, and old penalties can gradually soften if the user rebuilds good history.

### 6. Hard safety overrides

No amount of positive activity should fully cancel out serious fraud or unresolved safety events.

## Recommended data model changes

The existing `users` table already has several useful fields. Extend it with more trust metadata and add event history tables.

### 1. Extend `users`

Suggested additional fields:

- `trust_score_updated_at`
- `trust_score_version`
- `trust_band_reason`
- `cancellation_rate_30d`
- `completion_rate_90d`
- `trusted_visibility_multiplier`
- `booking_priority_multiplier`

### 2. Add `trust_score_events`

Store score-impacting events for auditability.

Suggested fields:

- `id`
- `user_id`
- `event_type`
- `source_domain` (`RENTAL`, `RIDE`, `AUTH`, `REVIEW`, `FRAUD`, `VERIFICATION`)
- `source_id`
- `delta_category`
- `delta_value`
- `reason_code`
- `metadata_json`
- `created_at`

Use this table for:

- debugging score changes
- admin review
- user-facing explanation generation
- model tuning later

### 3. Add `trust_score_snapshots`

Store periodic full recomputations.

Suggested fields:

- `id`
- `user_id`
- `trust_score`
- `trust_level`
- `completion_component`
- `review_component`
- `verification_component`
- `cancellation_component`
- `fraud_component`
- `override_state`
- `computed_at`

### 4. Add `trust_policy_overrides`

Allow admin or safety systems to force temporary policy states.

Suggested fields:

- `id`
- `user_id`
- `override_type` (`RESTRICT`, `LIMIT`, `ESCALATE_REVIEW`, `MANUAL_APPROVAL_ONLY`)
- `reason`
- `expires_at`
- `created_by`
- `created_at`

## Backend architecture

```text
Booking / Ride / Review / Auth / Fraud events
  -> Trust Event Listener
  -> Trust Signal Aggregator
  -> Trust Score Service
  -> User trust fields updated
  -> Ranking and policy services consume score
  -> Notification / websocket update published if needed
```

### Recommended services

#### `TrustScoreService`

Responsibilities:

- compute the full score
- apply caps, floors, and overrides
- persist score and band
- produce a safe explanation payload

#### `TrustSignalAggregator`

Responsibilities:

- collect booking, ride, review, verification, and fraud metrics
- calculate rolling rates such as cancellation rate and completion rate
- normalize raw values

#### `TrustPolicyService`

Responsibilities:

- translate score and overrides into product rules
- determine booking limits
- determine whether stricter approval is required

#### `TrustRankingService`

Responsibilities:

- expose ranking multipliers for:
  - item listing sort
  - ride cluster tie-breaks
  - booking queue prioritization

## API shape

The existing endpoint `/api/v1/trust/breakdown` can evolve into a richer explanation API.

Recommended response:

```json
{
  "trustScore": 74,
  "trustLevel": 2,
  "visibilityPriority": "HIGH",
  "bookingPolicy": "STANDARD",
  "positiveSignals": [
    "Verified identity",
    "12 successful bookings",
    "Strong recent ratings"
  ],
  "negativeSignals": [
    "Two recent cancellations"
  ],
  "factorSummary": {
    "bookingHistory": "strong",
    "reviews": "strong",
    "verification": "high",
    "fraudRisk": "low"
  },
  "lastUpdatedAt": "2026-04-03T12:30:00"
}
```

Do not expose raw fraud heuristics or private internal weights in the public API.

## Integration with current ShareRent modules

### Existing modules to reuse

- `TrustSystem` can remain the read API entry point but should delegate to a richer scoring service
- `TrustLevelService` can become the policy-band and eligibility layer
- `ReviewService` already updates user rating and should emit trust recalculation events
- `FraudDetectionService` and `AuthFraudDetectionService` already generate negative trust signals
- `TripRequest`, `RouteCluster`, and ride matching services can consume trust as a reranking factor

### Suggested implementation direction

1. Keep `trustScore` on `User` as the fast cached value.
2. Recompute on event boundaries with a deterministic service.
3. Store explanations and event history separately.
4. Use `trustLevel` for policy and `trustScore` for ranking.
5. Add admin review tools before turning on stronger restrictions.

## Rollout plan

### Phase 1: Deterministic trust scoring

- compute score from bookings, reviews, verification, and fraud
- expose breakdown API
- use score for listing rank and ride-matching tie-breaks only

### Phase 2: Policy enforcement

- introduce score-based approval friction
- adjust rental limits and booking access
- support manual safety overrides

### Phase 3: ML-assisted anomaly support

Optional later step:

- use ML for fraud or trust-risk prediction
- keep the final trust band and fairness caps deterministic
- use ML as a supporting signal, not the only decision-maker

## Success metrics

Measure whether the system improves:

- booking completion rate
- ride-group reliability
- repeat cancellation rate
- fraud flag incidence
- dispute rate
- review quality and response trust
- user satisfaction with safety and fairness

## Summary

The recommended trust system is:

- event-driven
- continuous and dynamic
- transparent at the category level
- resistant to manipulation
- compatible with the current ShareRent user, review, fraud, and ride-matching models

Most importantly, it separates:

- `trustScore` for ranking and visibility
- `trustLevel` for platform policy
- hard fraud or safety overrides for irreversible risk control

That structure keeps the platform safer for students without turning trust into an opaque black box.
