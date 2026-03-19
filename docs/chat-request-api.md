# Chat and Request API

## Rental requests

- `POST /api/v1/bookings`
  - Creates a rental booking with `status=REQUESTED`
  - Auto-creates a booking-scoped chat room
  - Adds a system message and owner notification
- `POST /api/v1/bookings/{id}/accept`
  - Marks booking `ACCEPTED`
  - Unlocks chat
  - Enables payment
- `POST /api/v1/bookings/{id}/reject`
  - Marks booking `REJECTED`
  - Leaves chat read-only

## Ride requests

- `POST /api/v1/trip-bookings/trip/{tripId}`
  - Creates a ride booking with `status=REQUESTED`
  - Auto-creates a ride-scoped chat room
- `POST /api/v1/trip-bookings/{id}/accept`
  - Marks ride booking `ACCEPTED`
  - Unlocks chat
- `POST /api/v1/trip-bookings/{id}/reject`
  - Marks ride booking `REJECTED`
  - Leaves chat read-only

## Chat REST

- `GET /api/v1/chats`
  - Lists current user's chat rooms
- `GET /api/v1/chats/by-booking/{bookingId}?bookingType=RENTAL|RIDE`
  - Opens chat directly from request or notification
- `GET /api/v1/chats/{chatId}`
  - Loads full chat history and marks inbound `SENT` messages as `DELIVERED`
- `POST /api/v1/chats/{chatId}/messages`
  - Sends `TEXT` or `IMAGE` messages
- `POST /api/v1/chats/{chatId}/image`
  - Uploads an image and sends an `IMAGE` chat message
- `POST /api/v1/chats/{chatId}/read`
  - Marks inbound messages as `READ`

## Chat realtime

- WebSocket endpoint: `/ws/chat`
- Client send event: `/app/chat.send_message`
- Client read event: `/app/chat.read_receipt`
- Subscribe for messages: `/topic/chats/{chatId}/receive_message`
- Subscribe for receipts: `/topic/chats/{chatId}/read_receipt`

## Admin

- `GET /api/v1/admin/chats/flagged`
  - Lists chats with `is_flagged=true`
- `GET /api/v1/admin/chats/{chatId}`
  - Read-only flagged chat history

## Security rules

- JWT required on every REST call
- JWT required in the STOMP `Authorization` header during WebSocket connect
- Chat access is limited to booking participants
- Admin chat access is allowed only for flagged chats
- Sender identity is always derived from JWT, never the request body
- Message sends are rate limited in the chat service
- Links and phone numbers are blocked in chat messages
