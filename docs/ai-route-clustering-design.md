# AI Route Clustering Design for Student Ride Sharing

## Goal

Build a real-time matching system that groups students with similar trips so the platform can:

- reduce per-seat ride cost
- increase vehicle seat utilization
- minimize driver detours
- keep pickup and drop decisions simple enough for students to trust

This design is written to fit the current ShareRent stack:

- Android client in `android/`
- Spring Boot backend in `backend/`
- existing route-share domain in `com.sharerent.routeshare`
- existing STOMP/WebSocket support in `WebSocketConfig`
- existing client-side routing integrations via OSRM and Google Directions

## What the system accepts

Each ride request should contain:

- `requestId`
- `userId`
- `campusId`
- `originLat`, `originLng`
- `destLat`, `destLng`
- `originAddress`, `destAddress`
- `departureTime`
- `timeFlexBeforeMin`, `timeFlexAfterMin`
- `seatsNeeded`
- optional `genderPreference`, `accessibilityNeeds`, `baggageSize`

The backend should also derive route features after request creation:

- route polyline
- route distance in meters
- route duration in seconds
- initial bearing
- origin geohash
- destination geohash
- route corridor cells

## What the system returns

For each matching decision, the system should output:

- a group of users suitable for a shared ride
- a confidence or suitability score
- optimized common pickup point
- optimized common drop point
- suggested shared route
- expected detour and travel time for each rider
- seat utilization summary

## Recommended approach

Use a hybrid pipeline instead of a single clustering algorithm:

1. Hard filter candidates by campus, time window, and geographic radius.
2. Build pairwise similarity scores using geospatial and temporal features.
3. Run DBSCAN on the pairwise distance matrix to identify dense ride groups and ignore noise.
4. Re-rank candidate clusters with an optimization step that favors lower detour and higher seat fill.
5. Compute common pickup and drop points with a medoid-based stop optimizer.
6. Re-run the same local process incrementally whenever a user joins, edits, or cancels a request.

Why this works:

- DBSCAN handles unknown cluster count well.
- DBSCAN naturally leaves unmatched riders as noise instead of forcing bad groupings.
- K-means is weaker here because the number of ride groups is not known in advance and cluster shapes are not spherical.
- Hierarchical clustering is still useful as a fallback for small candidate sets or for explainable admin tooling.

## High-level architecture

```text
Android App
  -> POST /api/v1/trip-requests
  -> subscribe to /user/queue/ride-clusters

Trip Request API
  -> persist request
  -> publish TripRequestChanged event

Route Feature Service
  -> fetch route polyline from OSRM or Google Directions
  -> derive bearing, distance, duration, route cells

Candidate Retrieval Service
  -> query nearby requests by campus + time bucket + geohash

Similarity Engine
  -> compute origin, destination, direction, overlap, and time scores

Cluster Engine
  -> DBSCAN or hierarchical clustering on custom distance

Stop Optimizer
  -> choose common pickup and drop points
  -> generate shared route

Match Publisher
  -> save cluster version
  -> notify impacted riders via WebSocket/push
```

## Data model changes

### 1. Extend `trip_requests`

The current `TripRequest` entity only stores addresses and departure time. It should be extended with coordinates and derived route fields.

Suggested new columns:

- `campus_id`
- `origin_lat`
- `origin_lng`
- `dest_lat`
- `dest_lng`
- `origin_geohash`
- `dest_geohash`
- `route_polyline`
- `route_distance_m`
- `route_duration_s`
- `direction_bearing_deg`
- `time_flex_before_min`
- `time_flex_after_min`
- `cluster_id`
- `cluster_version`
- `matching_score`
- `last_clustered_at`

### 2. Add `route_clusters`

Suggested fields:

- `id`
- `campus_id`
- `status` (`ACTIVE`, `PROPOSED`, `LOCKED`, `EXPIRED`)
- `pickup_lat`
- `pickup_lng`
- `pickup_address`
- `drop_lat`
- `drop_lng`
- `drop_address`
- `shared_polyline`
- `departure_time`
- `latest_join_time`
- `seat_capacity`
- `seats_reserved`
- `cluster_score`
- `estimated_cost_per_user`
- `cluster_version`
- `created_at`
- `updated_at`

### 3. Add `route_cluster_members`

Suggested fields:

- `id`
- `cluster_id`
- `trip_request_id`
- `pickup_walk_m`
- `drop_walk_m`
- `extra_detour_s`
- `fare_estimate`
- `member_score`
- `status` (`PENDING`, `ACCEPTED`, `DECLINED`, `CANCELLED`)

### 4. Add `route_cluster_events`

Use this for audit and analytics:

- request joined cluster
- request removed from cluster
- cluster recomputed
- rider accepted or declined match
- cluster split because of seat limits

## Core geospatial features

### 1. Origin proximity

Use the Haversine formula:

```text
d = 2R * asin(sqrt(
    sin^2((lat2 - lat1) / 2) +
    cos(lat1) * cos(lat2) * sin^2((lon2 - lon1) / 2)
))
```

Convert origin distance into a score:

```text
originScore = max(0, 1 - (originDistanceKm / maxOriginRadiusKm))
```

### 2. Destination proximity

```text
destinationScore = max(0, 1 - (destinationDistanceKm / maxDestinationRadiusKm))
```

### 3. Departure time proximity

```text
timeDeltaMin = abs(requestA.departureTime - requestB.departureTime)
timeScore = max(0, 1 - (timeDeltaMin / maxTimeWindowMin))
```

If students can tolerate soft windows, use the overlap of the two personal time windows rather than just the difference between requested times.

### 4. Direction similarity

Approximate route direction using the initial bearing from origin to destination:

```text
directionScore = (1 + cos(bearingDifferenceRadians)) / 2
```

This gives:

- `1.0` for same direction
- `0.5` for perpendicular corridors
- `0.0` for opposite direction

### 5. Route overlap percentage

Best production method:

1. snap each route polyline to road network coordinates
2. simplify the polyline
3. convert the route into fixed-size corridor cells, for example 150 m geohash or S2 cells
4. measure shared cells or shared buffered line length

Recommended overlap metric:

```text
overlapScore = sharedRouteMeters / min(routeLengthA, routeLengthB)
```

This favors riders where most of the shorter trip is already on the longer trip's corridor.

### 6. Detour penalty

After a candidate cluster is formed, estimate the new route with the extra stops:

```text
detourPenalty = min(1, addedDetourSeconds / maxAllowedDetourSeconds)
```

This should reduce the final cluster score instead of participating in the first-pass candidate search.

## Pairwise similarity scoring

A practical first version for ShareRent:

```text
similarityScore =
    0.20 * originScore +
    0.20 * destinationScore +
    0.25 * overlapScore +
    0.20 * timeScore +
    0.15 * directionScore
```

Then apply hard rejection rules before clustering:

- origin distance must be <= `maxOriginRadiusKm`
- destination distance must be <= `maxDestinationRadiusKm`
- time delta must be <= `maxTimeWindowMin`
- route overlap must be >= `minOverlapThreshold`
- direction score must be >= `minDirectionThreshold`

Convert similarity to clustering distance:

```text
pairwiseDistance = 1 - similarityScore
```

## Clustering strategy

### Primary algorithm: DBSCAN

Run DBSCAN on the filtered requests in a local neighborhood.

Inputs:

- distance matrix from `pairwiseDistance`
- `eps`: maximum pairwise distance allowed inside a cluster
- `min_samples`: minimum riders needed to create a shared ride

Recommended starting values:

- `eps = 0.35`
- `min_samples = 2`

Benefits:

- no need to know the number of ride groups in advance
- ignores isolated requests
- supports irregular geographic shapes better than K-means

### Secondary algorithm: hierarchical clustering

Use agglomerative clustering when:

- the candidate pool is small, for example fewer than 20 requests
- product wants an explainable dendrogram-like merge order
- you want an offline simulation baseline

### Why not K-means as the default

K-means can still be useful for pickup-stop zoning or depot discovery, but it should not be the main live ride matcher because:

- `k` is unknown in real time
- it forces every request into some cluster
- it does not directly support custom pairwise route overlap distances

## Common pickup and drop optimization

After a cluster is formed, the system should compute a shared pickup and drop plan.

### Pickup/drop candidate generation

Generate candidates from:

- each rider origin and destination
- snapped road points near those locations
- approved campus gates, hostels, bus bays, and landmark pickup zones

### Optimization objective

Choose pickup and drop points that minimize:

```text
sum(userWalkDistanceMeters)
+ lambda1 * totalDriverDetourMeters
+ lambda2 * routeComplexityPenalty
```

Subject to:

- rider walk distance <= configured limit, for example 250 m to 400 m
- driver detour <= configured limit, for example 8 to 12 minutes
- pickup point is road-safe and campus-approved

### Practical implementation

For the first version, use a medoid strategy:

1. evaluate every candidate pickup point against all riders in the cluster
2. keep the point with the lowest total cost
3. repeat for drop points
4. ask the routing provider for the final shared route:

```text
driver start -> common pickup -> intermediate stops if needed -> common drop -> driver end
```

If the cluster becomes too large, split it by vehicle capacity before stop optimization.

## Real-time dynamic updates

The system should update clusters every time a ride request changes.

### Trigger events

- new request created
- request edited
- request cancelled
- rider accepts or declines a match
- driver capacity changes

### Incremental reclustering flow

1. Publish a `TripRequestChanged` domain event.
2. Retrieve only nearby candidates using:
   - same `campus_id`
   - overlapping departure time bucket
   - nearby origin and destination geohash prefixes
3. Recompute pairwise scores only inside that impacted neighborhood.
4. Re-run DBSCAN for the impacted set.
5. Rebuild only changed clusters.
6. Increment `cluster_version`.
7. Push updates through WebSocket and optional FCM.

This avoids reclustering the whole city every time a student opens the app.

## Real-time API design

### Request creation

`POST /api/v1/trip-requests`

```json
{
  "originAddress": "Hostel Block A",
  "originLat": 12.9719,
  "originLng": 77.5937,
  "destAddress": "Engineering Gate 2",
  "destLat": 12.9781,
  "destLng": 77.6012,
  "departureTime": "2026-04-03T08:30:00",
  "timeFlexBeforeMin": 10,
  "timeFlexAfterMin": 15,
  "seatsNeeded": 1
}
```

### Cluster lookup

`GET /api/v1/ride-clusters/{clusterId}`

### Live updates

Reuse the existing STOMP setup and add topics such as:

- `/topic/campuses/{campusId}/ride-clusters`
- `/user/queue/ride-clusters`

### Example response

```json
{
  "clusterId": "rc_123",
  "clusterVersion": 5,
  "score": 0.87,
  "pickup": {
    "lat": 12.9724,
    "lng": 77.5941,
    "address": "Hostel Block A Gate"
  },
  "drop": {
    "lat": 12.9777,
    "lng": 77.6006,
    "address": "Engineering Gate 2"
  },
  "members": [
    {
      "userId": "u1",
      "walkToPickupM": 120,
      "walkFromDropM": 80,
      "etaDeltaMin": 4
    },
    {
      "userId": "u2",
      "walkToPickupM": 90,
      "walkFromDropM": 110,
      "etaDeltaMin": 3
    }
  ],
  "sharedRoute": {
    "polyline": "encoded_polyline_here",
    "distanceM": 4100,
    "durationS": 900
  }
}
```

## AI layer

To keep the first release reliable, use deterministic clustering with an AI re-ranking layer on top.

### Phase 1

Use hand-tuned weights and hard constraints.

### Phase 2

Collect training data from:

- accepted shared rides
- declined recommendations
- actual pickup delays
- actual detours
- final seat utilization

Train a model to predict:

- probability that a proposed cluster will be accepted
- expected detour dissatisfaction
- expected no-show risk

Useful model choices:

- gradient boosted trees for fast tabular learning
- pairwise ranking model for reranking candidate clusters
- contextual bandit for gradually improving weight selection by campus and time of day

Important rule:

The ML model should rerank or tune weights, but safety constraints should remain deterministic. Never let the model bypass hard limits like maximum walk distance or maximum detour.

## Performance and scaling

### Candidate retrieval

Do not compare every request to every other request. Use pre-filters:

- `campus_id`
- departure time bucket, for example 10-minute buckets
- geohash prefix around origin and destination
- request status = `OPEN`

### Route overlap speed

Precompute route corridor cells for each request and store them in a child table or serialized column. Shared-cell comparison is much faster than requesting full route geometry for every pair on every update.

### Concurrency

Use optimistic locking with `cluster_version` so users do not receive stale matches when multiple requests arrive at once.

### Failure fallback

If the routing provider is slow or unavailable:

- keep the request open
- use straight-line bearing and Haversine-only matching temporarily
- mark the cluster as provisional until route overlap is confirmed

## Suggested backend modules

New Spring components can live under `com.sharerent.routeshare.matching`:

- `RouteFeatureService`
- `CandidateRetrievalService`
- `RouteSimilarityService`
- `RideClusterEngine`
- `PickupDropOptimizer`
- `RideClusterService`
- `RideClusterRealtimePublisher`

Suggested persistence classes:

- `RouteCluster`
- `RouteClusterMember`
- `RouteClusterEvent`

## Suggested rollout plan

### Phase A: deterministic MVP

- extend `TripRequest` with coordinates and time flexibility
- derive route geometry
- build pairwise similarity scoring
- run local DBSCAN
- return proposed shared groups with common pickup and drop

### Phase B: production hardening

- add cluster versioning
- add WebSocket updates
- add acceptance and decline flows
- add metrics and admin observability

### Phase C: AI optimization

- train acceptance and detour prediction models
- campus-specific threshold tuning
- dynamic pricing and incentive experiments

## Key metrics

Track these from day one:

- average seats filled per ride
- match rate
- acceptance rate of proposed clusters
- average rider walk distance
- average driver detour
- average matching latency
- cost per rider versus solo ride baseline
- cluster churn rate after new user arrivals

## Recommended defaults for a student campus launch

Good starting thresholds for a campus-focused rollout:

- origin radius: `0.8 km`
- destination radius: `1.0 km`
- time window: `20 minutes`
- minimum route overlap: `0.55`
- maximum pickup walk distance: `300 m`
- maximum driver detour: `10 minutes`
- minimum cluster size: `2`
- target vehicle capacity: `3` to `4`

These should be configurable per campus because hostel layouts, gate access, and class-change traffic patterns vary widely.

## Summary

The best fit for ShareRent is a hybrid route-clustering system that:

- filters requests using Haversine distance and time windows
- scores route similarity using origin, destination, direction, and overlap
- clusters with DBSCAN to handle unknown group counts and noisy requests
- optimizes shared pickup and drop points after clustering
- updates only the impacted local neighborhood in real time
- adds AI later as a reranking and threshold-tuning layer, not as a replacement for safety rules
