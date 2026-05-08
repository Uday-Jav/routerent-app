# Group Ride Formation System Design

## Goal

Form real-time shared ride groups for students traveling in similar directions, then suggest a shared cab option with clear fare split logic.

The system should:

- accept origin, destination, and time from students
- automatically detect nearby riders with similar routes
- form groups using route clustering
- suggest a shared cab when a group reaches the minimum size
- calculate estimated shared cost per user
- update the group live as riders join, leave, or change plans

This design builds on the current ShareRent route-share backend and the clustering work already added in:

- `docs/ai-route-clustering-design.md`
- `TripRequest`
- `RouteCluster`
- `RouteClusterMember`
- `RideClusterService`
- STOMP topics for ride-cluster updates

## Product flow

### Rider flow

1. Student submits:
   - origin
   - destination
   - departure time
2. System:
   - finds similar riders
   - forms or updates a ride group
   - shows estimated pickup and drop
   - shows estimated cost split
3. When the group is big enough, system suggests:
   - shared cab option
   - per-user cost
   - ETA and detour summary
4. Riders can:
   - join
   - leave
   - accept the suggested group

## Core rules

### Group formation rule

Use the existing route-clustering engine to group riders based on:

- origin proximity
- destination proximity
- route overlap
- direction similarity
- departure-time proximity

### Cab suggestion rule

Only show a cab booking recommendation when:

- cluster size >= configured minimum group size
- all riders are still active
- group remains within detour and walk-distance thresholds

Recommended starting minimum:

- `minGroupSizeForCab = 2`

Recommended stronger commercial threshold:

- promote more aggressively at `3+` riders

### Real-time update rule

Recompute only the impacted neighborhood when:

- new rider joins
- rider edits route or time
- rider cancels
- group size drops below threshold

## Recommended architecture

```text
Android App
  -> POST /api/v1/trip-requests
  -> subscribe to /user/queue/ride-clusters

Trip Request Service
  -> persist rider request
  -> enrich route features

Route Clustering Engine
  -> compute pairwise similarity
  -> build clusters with DBSCAN or hierarchical fallback

Group Ride Service
  -> promote qualifying clusters to cab-eligible groups
  -> compute fare split
  -> generate booking suggestion

Realtime Publisher
  -> notify riders and campus feed
```

## Data model

### Reuse existing route-cluster entities

The existing cluster model already fits much of the group-formation need:

- `trip_requests`
- `route_clusters`
- `route_cluster_members`

### Add `ride_group_quotes`

This should store the booking suggestion shown to riders.

Suggested fields:

- `id`
- `cluster_id`
- `provider_type` (`ESTIMATED`, `MANUAL`, `PARTNER_API`)
- `vehicle_type`
- `vehicle_capacity`
- `estimated_total_fare`
- `estimated_distance_m`
- `estimated_duration_s`
- `fare_split_strategy` (`EQUAL`, `DISTANCE_WEIGHTED`)
- `quote_status` (`ACTIVE`, `EXPIRED`, `BOOKED`, `SUPERSEDED`)
- `created_at`
- `expires_at`

### Add `ride_group_quote_members`

Suggested fields:

- `id`
- `quote_id`
- `trip_request_id`
- `share_amount`
- `share_ratio`
- `pickup_walk_m`
- `drop_walk_m`
- `extra_travel_s`

If external cab integration is added later, these tables become the right place to store provider quotes and final split values.

## Group formation logic

### Input

Each rider request should include:

- origin address and coordinates
- destination address and coordinates
- departure time
- seats needed
- optional time flexibility

### Candidate search

Use the current route-clustering neighborhood logic:

- same campus
- same time bucket
- nearby origin or destination geohash
- active request status

### Clustering

Use the existing deterministic matcher:

- DBSCAN as the default live matcher
- hierarchical fallback for small candidate sets

This keeps ride formation consistent with the existing route-clustering design rather than creating a second grouping engine.

## Cab suggestion logic

Once a cluster is formed, determine whether it should surface as a cab suggestion.

### Cab eligibility checks

- cluster size >= minimum rider threshold
- total seats <= vehicle capacity
- average walk distance within threshold
- average detour within threshold
- cluster score above minimum confidence threshold

### Suggested vehicle type

Basic heuristic:

- `2 riders` -> bike taxi or hatchback
- `3 riders` -> hatchback or sedan
- `4 riders` -> sedan or SUV

The platform can start with internal estimates and later replace them with aggregator API quotes.

## Fare split strategies

### 1. Equal split

Use when:

- riders have very similar trip lengths
- pickup and drop are mostly shared

Formula:

```text
shareAmount = totalFare / riderCount
```

### 2. Distance-weighted split

Use when:

- riders join or exit at different points
- trip lengths vary materially

Formula:

```text
shareRatio(user) = userSharedDistance / sum(allUserSharedDistances)
shareAmount(user) = totalFare * shareRatio(user)
```

### Recommended policy

Start with:

- equal split when rider trip distances are within 15 percent of one another
- distance-weighted split otherwise

This keeps pricing simple in common student use cases while staying fair when routes differ.

## Fare estimation

For the MVP, use a platform estimate rather than a live cab provider dependency.

Example:

```text
estimatedFare =
    baseFare +
    (distanceKm * perKmRate) +
    (durationMin * perMinuteRate)
```

Then apply split strategy.

Suggested city-specific tuning inputs:

- campus city
- peak or off-peak time
- vehicle type

If live provider APIs are added later, replace only the quote calculation stage, not the clustering stage.

## Output shown to users

For each formed group, return:

- formed group with rider count
- pickup point
- drop point
- suggested vehicle type
- estimated total fare
- estimated cost per user
- split strategy used
- ETA and detour summary

Example response:

```json
{
  "groupId": "rg_123",
  "status": "CAB_ELIGIBLE",
  "riderCount": 3,
  "pickup": {
    "address": "Hostel Block A Gate",
    "lat": 12.9724,
    "lng": 77.5941
  },
  "drop": {
    "address": "Engineering Gate 2",
    "lat": 12.9777,
    "lng": 77.6006
  },
  "cabOption": {
    "vehicleType": "HATCHBACK",
    "estimatedTotalFare": 180.0,
    "fareSplitStrategy": "EQUAL"
  },
  "members": [
    {
      "tripRequestId": "tr_1",
      "estimatedShare": 60.0
    },
    {
      "tripRequestId": "tr_2",
      "estimatedShare": 60.0
    },
    {
      "tripRequestId": "tr_3",
      "estimatedShare": 60.0
    }
  ]
}
```

## Real-time updates

### Triggers

- rider joins cluster
- rider leaves cluster
- departure time changes
- cluster size grows to minimum cab threshold
- cluster falls below threshold

### WebSocket topics

Reuse the current topics:

- `/user/queue/ride-clusters`
- `/topic/campuses/{campusId}/ride-clusters`

The per-user payload should include:

- latest group size
- whether cab suggestion is active
- updated estimated fare per rider
- reason for change, for example `RIDER_JOINED`, `RIDER_LEFT`, `QUOTE_UPDATED`

## Suggested API surface

### Existing request creation

- `POST /api/v1/trip-requests`

### Group lookup

- `GET /api/v1/ride-clusters/my`
- `GET /api/v1/ride-clusters/{clusterId}`

### Recommended additions

- `GET /api/v1/ride-clusters/{clusterId}/quote`
- `POST /api/v1/ride-clusters/{clusterId}/accept`
- `POST /api/v1/ride-clusters/{clusterId}/leave`

## Recommended backend modules

Keep clustering where it already lives and add a booking layer on top.

Suggested package:

- `com.sharerent.routeshare.grouping`

Suggested services:

- `RideGroupQuoteService`
- `RideFareSplitService`
- `RideGroupRecommendationService`
- `RideGroupRealtimePublisher`

## Rollout plan

### Phase 1

- reuse existing route clustering
- add group-size threshold for cab suggestion
- compute estimated fare internally
- show equal split

### Phase 2

- add distance-weighted split
- add quote persistence and expiration
- add rider accept or leave state

### Phase 3

- integrate real provider quotes
- add surge-aware pricing
- add payment collection and booking confirmation

## Metrics

Track:

- group formation rate
- average riders per group
- share of clusters that become cab-eligible
- average cost reduction versus solo ride
- rider acceptance rate
- average wait time until group formation
- fare split disputes or abandonment rate

## Summary

The best fit for ShareRent is a group ride formation system that:

- uses the existing route clustering engine to form groups
- recommends a shared cab only after a minimum group size is reached
- computes simple, explainable fare splits
- updates riders live as group membership changes
- improves student mobility efficiency while reducing travel cost
