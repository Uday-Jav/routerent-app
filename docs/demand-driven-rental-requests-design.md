# Demand-Driven Rental Request System Design

## Goal

Enable students to post item requests when supply is not already visible in the marketplace, so owners with matching inventory can respond and the platform can convert unmet demand into rentals.

The system should:

- let users request specific items such as laptops, bikes, calculators, books, or lab equipment
- notify nearby owners with matching inventory
- let owners respond with offers
- dynamically match requests against current and newly listed inventory
- optionally prioritize urgent or high-demand requests
- suggest similar available items when an exact match is not found

This design is written to fit the current ShareRent backend:

- existing `OrgRequest` and `org_requests` model in `com.sharerent.marketplace`
- existing `Item`, `ItemService`, `ItemRepository`, and nearby-item flows
- existing `NotificationService` and FCM push delivery
- existing `Campus` and user-campus association

## Product flow

### Requester flow

1. Student creates an item request with:
   - item name
   - duration
   - budget
   - location
2. System immediately:
   - finds matching inventory
   - suggests similar items
   - notifies likely owners nearby
3. Requester receives:
   - direct owner offers
   - recommended listings
   - status updates as new inventory appears
4. Request is fulfilled when the requester accepts an offer or books a matched listing.

### Owner flow

1. Owner gets a push or in-app notification about a nearby request matching their listing.
2. Owner can:
   - send an offer using an existing listed item
   - create a new listing and attach it to the request
   - ignore the request
3. Owner sees demand signals for items students frequently need.

## Recommended architecture

```text
Android App
  -> POST /api/v1/item-requests
  -> subscribe to /user/queue/item-requests

Item Request API
  -> persist request
  -> publish ItemRequestChanged event

Inventory Match Service
  -> query nearby active items
  -> score exact and similar matches

Owner Notification Service
  -> find owners of top matches
  -> send in-app notification + FCM

Offer Service
  -> owners respond with price, availability, and notes

Dynamic Match Updater
  -> rerun matching when:
     - new request is created
     - item listing is created or updated
     - item becomes unavailable or available again

Fulfillment Service
  -> convert accepted offer into booking
  -> close request
```

## Data model

### 1. Evolve `org_requests` into `item_requests`

The existing `org_requests` table is close to a lightweight demand signal but not yet detailed enough for rental matching.

Recommended fields:

- `id`
- `requester_id`
- `campus_id`
- `item_name`
- `item_category`
- `description`
- `duration_value`
- `duration_unit`
- `budget_min`
- `budget_max`
- `location_label`
- `location_lat`
- `location_lng`
- `location_geohash`
- `urgency_level`
- `requested_from`
- `requested_until`
- `status` (`OPEN`, `MATCHED`, `FULFILLED`, `EXPIRED`, `CANCELLED`)
- `priority_score`
- `demand_score`
- `best_match_item_id`
- `fulfilled_booking_id`
- `created_at`
- `updated_at`

If migration risk is low, rename the domain model from `OrgRequest` to `ItemRequest`. If not, keep the table and entity for compatibility and add these fields incrementally.

### 2. Add `item_request_offers`

Each owner response should be explicit, versioned, and reviewable.

Suggested fields:

- `id`
- `item_request_id`
- `owner_id`
- `item_id`
- `offered_price`
- `deposit_amount`
- `available_from`
- `available_until`
- `pickup_location`
- `message`
- `status` (`OPEN`, `ACCEPTED`, `DECLINED`, `WITHDRAWN`, `EXPIRED`)
- `match_score`
- `created_at`
- `updated_at`

### 3. Add `item_request_matches`

This stores system-generated recommendations, even before an owner explicitly sends an offer.

Suggested fields:

- `id`
- `item_request_id`
- `item_id`
- `owner_id`
- `match_type` (`EXACT`, `SIMILAR`, `OWNER_OFFER`)
- `distance_m`
- `match_score`
- `is_notified`
- `last_notified_at`
- `created_at`

## Request creation API

`POST /api/v1/item-requests`

```json
{
  "itemName": "Laptop",
  "itemCategory": "ELECTRONICS",
  "description": "Need a laptop for a coding competition",
  "durationValue": 3,
  "durationUnit": "DAY",
  "budgetMin": 300,
  "budgetMax": 700,
  "locationLabel": "Hostel Block B",
  "locationLat": 12.9719,
  "locationLng": 77.5938,
  "urgencyLevel": "HIGH",
  "requestedFrom": "2026-04-04",
  "requestedUntil": "2026-04-07"
}
```

## Matching strategy

### Hard filters

Before ranking, filter inventory by:

- same campus
- item is active and rentable
- owner is active
- listing dates overlap the requested duration
- item category is compatible
- item is within configured distance radius
- item does not violate trust or deposit rules

### Match scoring

Use a weighted score for top candidates:

```text
matchScore =
    0.30 * itemTextSimilarity +
    0.20 * categorySimilarity +
    0.20 * distanceScore +
    0.15 * budgetFitScore +
    0.10 * durationFitScore +
    0.05 * ownerQualityScore
```

Where:

- `itemTextSimilarity` compares request item name plus description to listing title and description
- `categorySimilarity` rewards exact category matches
- `distanceScore` uses Haversine distance from request location to item location
- `budgetFitScore` rewards listings inside budget and soft-penalizes slight overages
- `durationFitScore` checks whether the item is available for the requested window
- `ownerQualityScore` uses rating, trust level, and fulfillment history

### Distance scoring

```text
distanceScore = max(0, 1 - (distanceKm / maxRadiusKm))
```

For campus-first launches, a starting search radius of `3 km` to `5 km` is usually enough.

## Notifications

### Owner notifications

Notify only the best owner candidates to reduce spam.

Suggested notification rule:

- notify top `N` owners whose listings exceed a minimum `matchScore`
- suppress duplicate notifications for the same owner and request within a cooldown window
- send immediate push for urgent requests
- send digest-style batched notifications for low-urgency requests

Suggested notification payload:

- requested item name
- budget range
- duration
- pickup area
- urgency
- quick action to offer matching item

### Requester notifications

Requester should be notified when:

- a new offer arrives
- a stronger match becomes available
- similar items are suggested
- request expires with no offers

## Owner offer flow

### Offer creation

`POST /api/v1/item-requests/{requestId}/offers`

Owners should be able to:

- select one of their existing items
- propose price and deposit
- confirm availability window
- send optional message

### Offer acceptance

When requester accepts:

1. create a booking using the selected item
2. lock availability for the requested duration
3. mark request as `FULFILLED`
4. auto-close competing offers

## Dynamic inventory matching

The system should not only match on request creation. It should also re-check matches whenever supply changes.

### Triggers

- new item request created
- item listing created
- item listing updated
- item availability changes
- item is booked or becomes unavailable
- request budget or duration changes

### Dynamic update flow

1. Persist request or inventory change.
2. Publish an `ItemRequestChanged` or `ItemInventoryChanged` event.
3. Recompute only impacted requests in the same campus and geohash neighborhood.
4. Update `item_request_matches`.
5. Notify newly relevant owners or requesters.

This keeps the marketplace demand-driven without forcing users to manually keep checking.

## Similar item suggestions

When exact inventory is missing, show alternatives instead of a dead end.

Examples:

- request for "MacBook" -> suggest "Dell XPS", "ThinkPad", "HP Pavilion"
- request for "Bike" -> suggest "cycle", "scooter", "electric bicycle"
- request for "Engineering books" -> suggest category-matching bundles

### Suggestion approach

Use:

- keyword synonym map
- category similarity
- lightweight semantic tags on listings
- historical co-acceptance patterns later

For the MVP, a category and keyword synonym map is enough.

## Optional prioritization

### Urgency score

Prioritize requests where:

- requested start date is very close
- user marks request urgent
- event or exam-related keywords are present

### Demand score

Increase visibility for requests where:

- many similar requests exist
- similar items are repeatedly searched for
- supply is low and response rate is low

Example:

```text
priorityScore =
    0.50 * urgencyScore +
    0.30 * demandScore +
    0.20 * recencyScore
```

Use this score to:

- order requests in owner dashboards
- choose notification priority
- highlight supply gaps in admin analytics

## Suggested backend modules

Recommended package:

- `com.sharerent.marketplace.requests`

Suggested services:

- `ItemRequestService`
- `ItemRequestMatchService`
- `ItemRequestOfferService`
- `ItemRequestNotificationService`
- `ItemRequestRealtimePublisher`

Suggested persistence objects:

- `ItemRequest`
- `ItemRequestOffer`
- `ItemRequestMatch`

## Real-time and API surface

### APIs

- `POST /api/v1/item-requests`
- `GET /api/v1/item-requests/my`
- `GET /api/v1/item-requests/open`
- `POST /api/v1/item-requests/{id}/offers`
- `POST /api/v1/item-requests/offers/{offerId}/accept`
- `POST /api/v1/item-requests/{id}/cancel`

### Realtime

Reuse the current WebSocket stack:

- `/user/queue/item-requests`
- `/topic/campuses/{campusId}/item-requests`

## Analytics and marketplace efficiency

Track:

- requests posted per campus
- request fulfillment rate
- average time to first offer
- average time to fulfillment
- items with repeated unmet demand
- owner notification open and response rate
- conversion rate from request to booking

These metrics help identify inventory gaps and validate whether the feature improves marketplace liquidity.

## Recommended rollout

### Phase 1

- upgrade current `OrgRequest` flow into a proper item request flow
- add location, budget, and duration
- add system-generated matches
- notify top nearby owners

### Phase 2

- add owner offers and request acceptance flow
- add similar item suggestions
- add campus feed and realtime updates

### Phase 3

- add urgency and demand-based prioritization
- add admin demand analytics
- add AI-assisted ranking for better owner targeting

## Summary

The best fit for ShareRent is a demand-driven rental request system that:

- lets students request items with name, duration, budget, and location
- dynamically matches requests to nearby inventory
- notifies likely owners instead of waiting for passive browsing
- lets owners respond with explicit offers
- suggests similar available items when exact supply is missing
- optionally prioritizes urgent or high-demand requests to improve marketplace efficiency
