# Dynamic Pricing System Design

## Goal

Build a fair, transparent dynamic pricing system for the student rental and ride-sharing platform that:

- adjusts rental and ride prices using real demand and supply signals
- increases earnings when demand is high and supply is limited
- reduces prices when supply is high and demand is weak
- avoids extreme or confusing prices through hard caps and transparency rules

This design is written to fit the current ShareRent backend:

- existing `Item` pricing fields such as `pricePerDay` and `isDynamicPricingEnabled`
- existing placeholder `AiPricingService`
- existing `Trip` ride pricing fields such as `pricePerSeat` and `estimatedFare`
- campus-aware user and item models
- existing notification and realtime infrastructure

## Scope

The pricing system should support two pricing surfaces:

### 1. Rental pricing

Examples:

- laptop per day
- bike per day
- room per night
- projector per weekend

### 2. Ride-share pricing

Examples:

- price per seat
- shared cab recommendation price
- adjusted fare during peak departure windows

## Core inputs

The system should continuously observe:

- number of active users searching for an item or ride
- number of available listings or seats
- time of day
- peak usage hours
- historical demand trends
- campus or location

Recommended derived signals:

- active searches in the last 5, 15, and 60 minutes
- available listings count by category and campus
- available seats by route corridor and departure window
- booking conversion rate by category and time bucket
- average response time for item requests or ride matches
- historical cancellation rate

## Recommended architecture

```text
Android App
  -> requests item or ride search results
  -> sees price explanation and live recommendation

Search + Inventory APIs
  -> emit demand and supply activity events

Pricing Signal Aggregator
  -> computes search volume, availability, peak hour, and historical trend signals

Dynamic Pricing Engine
  -> calculates recommended price multiplier
  -> enforces floor and cap rules

Price Recommendation Service
  -> returns suggested price for:
     - item owners
     - drivers
     - shared cab groups

Realtime Update Publisher
  -> updates prices or recommendations when market state changes

Analytics + Forecasting
  -> trains later models for demand prediction
```

## Pricing philosophy

Because the platform serves students, the pricing engine should optimize for both provider earnings and fairness.

Principles:

- dynamic pricing must be explainable
- prices must remain bounded
- students should see why prices changed
- owners and drivers receive recommendations, not opaque forced prices, unless product explicitly enables auto-pricing
- ML may forecast demand, but safety and fairness limits stay deterministic

## Data model

### 1. Extend pricing metadata on items

The current `Item` model already has `isDynamicPricingEnabled`. Add fields such as:

- `base_price_per_day`
- `min_price_per_day`
- `max_price_per_day`
- `last_recommended_price`
- `last_pricing_multiplier`
- `pricing_strategy` (`MANUAL`, `RECOMMENDED`, `AUTO_DYNAMIC`)
- `pricing_last_refreshed_at`

### 2. Extend pricing metadata on trips

Suggested ride-side fields:

- `base_price_per_seat`
- `min_price_per_seat`
- `max_price_per_seat`
- `last_recommended_price_per_seat`
- `last_pricing_multiplier`
- `pricing_strategy`
- `pricing_last_refreshed_at`

### 3. Add `pricing_signal_snapshots`

Store aggregated market state over time.

Suggested fields:

- `id`
- `campus_id`
- `domain` (`RENTAL`, `RIDE`)
- `category_or_route_key`
- `time_bucket`
- `active_searches`
- `available_supply`
- `active_bookings`
- `conversion_rate`
- `peak_hour_score`
- `historical_demand_index`
- `created_at`

### 4. Add `pricing_recommendations`

Store the exact recommendation returned to users and providers.

Suggested fields:

- `id`
- `entity_type` (`ITEM`, `TRIP`, `RIDE_CLUSTER`)
- `entity_id`
- `campus_id`
- `base_price`
- `recommended_price`
- `pricing_multiplier`
- `demand_score`
- `supply_score`
- `location_score`
- `peak_score`
- `historical_score`
- `reason_summary`
- `expires_at`
- `created_at`

## Signal computation

### Demand score

Demand increases when:

- many users are actively searching
- request volume is rising
- booking conversion is high
- recent similar requests were fulfilled quickly

Example normalized score:

```text
demandScore = normalize(
    0.50 * recentActiveSearches +
    0.20 * requestCreationRate +
    0.20 * bookingConversionRate +
    0.10 * clickThroughOrDetailViews
)
```

### Supply score

Supply increases when:

- many active listings exist
- many seats remain available
- similar items are abundant nearby

Example normalized score:

```text
supplyScore = normalize(
    0.60 * availableListingsOrSeats +
    0.25 * recentNewSupply +
    0.15 * idleInventoryRate
)
```

### Peak time score

Peak score should increase during:

- class start windows
- class end windows
- Friday evening departure periods
- campus event or holiday travel peaks

For rentals, peak score can depend on:

- weekends
- exam weeks
- project submission weeks

### Location score

Location score should reflect campus-specific micro-markets:

- some campuses have denser demand
- some hostels or gates create route bottlenecks
- some inventory categories are highly local

The system should compute pricing by campus first, then optionally by sub-zone.

### Historical demand score

Historical demand should measure:

- same category demand at same hour and weekday
- same route demand at same departure bucket
- seasonal trends such as semester starts, exams, festival travel, or placement season

## Pricing logic

### High-level rule

- increase price when demand is high and supply is low
- decrease price when demand is low and supply is high
- keep multiplier inside configured minimum and maximum bounds

### Recommended pricing formula

For a first deterministic version:

```text
marketPressure = 
    0.40 * demandScore +
    0.20 * peakScore +
    0.20 * historicalDemandScore +
    0.20 * locationScore -
    0.50 * supplyScore
```

Convert pressure into a bounded multiplier:

```text
rawMultiplier = 1.0 + marketPressure
boundedMultiplier = clamp(rawMultiplier, minMultiplier, maxMultiplier)
recommendedPrice = basePrice * boundedMultiplier
```

### Suggested default caps

#### Rentals

- `minMultiplier = 0.85`
- `maxMultiplier = 1.35`

#### Ride share

- `minMultiplier = 0.90`
- `maxMultiplier = 1.40`

These caps keep pricing movement visible but not predatory.

### Additional floor and ceiling rules

Always enforce:

- owner-defined minimum price
- owner-defined maximum price
- platform fairness cap
- campus-specific affordability cap if enabled

Final rule:

```text
finalPrice = min(
    max(recommendedPrice, providerMinPrice, platformMinPrice),
    providerMaxPrice,
    platformMaxPrice
)
```

## Rental pricing flow

### Price recommendation for item owners

When an owner creates or edits an item:

1. system reads category, location, and current supply-demand state
2. system calculates recommended daily price
3. owner sees:
   - current manual price
   - suggested price
   - reason explanation

Example reason summary:

- demand is high for laptops near your campus this evening
- only 4 similar listings are active nearby
- recommended price is 12% above your base rate

### Real-time rental price refresh

Recompute rental pricing when:

- search demand spikes
- new competing items are listed
- an item becomes booked or unavailable
- peak hour window starts or ends

## Ride pricing flow

### Driver price recommendation

When a driver offers a ride:

1. system estimates a baseline fare from distance and time
2. system applies route, time, and seat-supply pressure
3. driver sees suggested `pricePerSeat`

Inputs can include:

- active riders searching nearby
- available driver seats on similar corridors
- departure time bucket
- campus gate congestion patterns

### Shared cab pricing

For grouped riders, dynamic pricing applies to:

- estimated total cab fare
- suggested split fairness
- provider-side booking recommendation

The cab quote layer should use the group size and route efficiency to reduce per-user cost when clustering improves seat utilization.

## Real-time updates

### Triggers

- new item searches
- new ride searches
- listing activation or deactivation
- seat count changes
- booking created or cancelled
- peak hour start or end

### Real-time behavior

Do not recompute every entity globally on every event. Update the impacted local market only:

- same campus
- same item category for rentals
- same route corridor and time bucket for rides

### WebSocket topics

Reuse the current realtime stack and add pricing-specific channels later if needed:

- `/user/queue/pricing`
- `/topic/campuses/{campusId}/pricing`

## Transparent pricing display

Transparency is required for trust.

### For students

Show:

- current displayed price
- whether pricing is normal, low-demand, or high-demand
- short explanation such as:
  - "High demand in your area"
  - "More seats available now"
  - "Weekend peak pricing"

### For owners and drivers

Show:

- their base price
- recommended price
- multiplier percent
- top reasons affecting the recommendation

Avoid:

- unexplained surge labels
- highly volatile minute-by-minute changes
- sudden large jumps without a reason summary

## Stability controls

To keep prices fair and calm:

- rate-limit how often price can change, for example once every 10 to 15 minutes
- smooth noisy signals using moving averages
- require a minimum signal delta before changing recommendation
- avoid updating price from tiny search fluctuations

Example:

```text
if abs(newRecommendedPrice - currentRecommendedPrice) < 5%:
    keep current recommendation
```

## Optional machine learning layer

ML should forecast demand trends, not replace fairness rules.

### Good ML use cases

- predict near-future demand by category, campus, and hour
- forecast likely seat shortages on certain corridors
- estimate booking probability at different price points
- improve owner or driver recommendation timing

### Candidate models

- gradient boosted trees for tabular demand forecasting
- time-series forecasting per campus and category
- ranking model for price recommendation confidence

### Important rule

Model outputs should feed:

- `predictedDemandScore`
- `predictedSupplyTightness`
- `confidence`

But the final price must still pass deterministic caps and fairness constraints.

## Suggested backend modules

Recommended packages:

- `com.sharerent.pricing`
- or split into:
  - `com.sharerent.marketplace.pricing`
  - `com.sharerent.routeshare.pricing`

Suggested services:

- `PricingSignalAggregator`
- `DynamicPricingEngine`
- `RentalPricingService`
- `RidePricingService`
- `PricingRecommendationService`
- `PricingRealtimePublisher`

Suggested repositories:

- `PricingSignalSnapshotRepository`
- `PricingRecommendationRepository`

## Suggested APIs

### Rental

- `GET /api/v1/items/{id}/pricing/recommendation`
- `POST /api/v1/items/{id}/pricing/refresh`

### Rides

- `GET /api/v1/trips/{id}/pricing/recommendation`
- `GET /api/v1/ride-clusters/{id}/pricing/recommendation`

### Admin and analytics

- `GET /api/v1/admin/pricing/signals`
- `GET /api/v1/admin/pricing/recommendations`

## Metrics

Track:

- provider adoption rate of recommended prices
- booking conversion before and after pricing changes
- average earnings uplift
- student complaint or abandonment rate
- average price change magnitude
- affordability ratio by campus
- percentage of recommendations hitting caps

These help ensure the system improves efficiency without hurting trust.

## Rollout plan

### Phase 1

- replace placeholder pricing logic with deterministic signal-based recommendations
- support owner and driver recommendation only
- add transparent explanation text

### Phase 2

- add realtime local-market refreshes
- add capped automatic pricing for opted-in providers
- add analytics dashboards

### Phase 3

- add ML demand forecasting
- add campus-specific policy tuning
- add A/B testing for multiplier weights and caps

## Summary

The best fit for ShareRent is a capped, transparent dynamic pricing system that:

- responds to demand, availability, location, and peak hours
- updates prices in near real time without excessive volatility
- recommends fair prices to owners and drivers
- explains price changes clearly to students
- uses machine learning later for forecasting, while keeping final pricing rules deterministic and fair
