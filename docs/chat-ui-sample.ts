import { Client } from "@stomp/stompjs";

type ChatParticipant = {
  id: string;
  fullName: string;
  profilePhotoUrl?: string | null;
  role: "REQUESTER" | "PROVIDER";
};

type ChatMessage = {
  id: string;
  chatId: string;
  bookingId: string;
  listingId: string;
  senderId?: string | null;
  senderName: string;
  senderProfilePhotoUrl?: string | null;
  message?: string | null;
  type: "TEXT" | "IMAGE" | "SYSTEM";
  status: "SENT" | "DELIVERED" | "READ";
  imageUrl?: string | null;
  systemMessage: boolean;
  createdAt: string;
};

type ChatRoom = {
  id: string;
  bookingId: string;
  listingId: string;
  bookingType: "RENTAL" | "RIDE";
  bookingStatus: string;
  readOnly: boolean;
  flagged: boolean;
  paymentEnabled: boolean;
  unreadCount: number;
  requester: ChatParticipant;
  provider: ChatParticipant;
  messages: ChatMessage[];
};

type NotificationItem = {
  referenceId: string;
  type: string;
};

export async function openChatFromNotification(
  apiBaseUrl: string,
  jwt: string,
  notification: NotificationItem,
) {
  const bookingType = notification.type.startsWith("RIDE_") ? "RIDE" : "RENTAL";
  const response = await fetch(
    `${apiBaseUrl}/api/v1/chats/by-booking/${notification.referenceId}?bookingType=${bookingType}`,
    {
      headers: { Authorization: `Bearer ${jwt}` },
    },
  );

  if (!response.ok) {
    throw new Error("Unable to open chat");
  }

  const chat: ChatRoom = await response.json();
  return {
    chat,
    canMessage: !chat.readOnly,
    showPaymentButton: chat.paymentEnabled,
    requestState: normalizeRequestState(chat.bookingStatus),
  };
}

export function connectChatSocket(
  socketBaseUrl: string,
  jwt: string,
  chatId: string,
  handlers: {
    onMessage: (message: ChatMessage) => void;
    onReceipt: (receipt: { chatId: string; messageIds: string[]; status: string }) => void;
  },
) {
  const client = new Client({
    brokerURL: `${socketBaseUrl}/ws/chat`,
    connectHeaders: {
      Authorization: `Bearer ${jwt}`,
    },
  });

  client.onConnect = () => {
    client.subscribe(`/topic/chats/${chatId}/receive_message`, frame => {
      handlers.onMessage(JSON.parse(frame.body));
    });

    client.subscribe(`/topic/chats/${chatId}/read_receipt`, frame => {
      handlers.onReceipt(JSON.parse(frame.body));
    });
  };

  client.activate();
  return client;
}

export async function sendTextMessage(
  apiBaseUrl: string,
  jwt: string,
  chatId: string,
  message: string,
) {
  const response = await fetch(`${apiBaseUrl}/api/v1/chats/${chatId}/messages`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${jwt}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      message,
      type: "TEXT",
    }),
  });

  if (!response.ok) {
    throw new Error("Message send failed");
  }

  return (await response.json()) as ChatMessage;
}

export async function markChatRead(apiBaseUrl: string, jwt: string, chatId: string) {
  await fetch(`${apiBaseUrl}/api/v1/chats/${chatId}/read`, {
    method: "POST",
    headers: { Authorization: `Bearer ${jwt}` },
  });
}

export function normalizeRequestState(status: string) {
  if (status === "REQUESTED" || status === "PENDING") return "Pending";
  if (status === "ACCEPTED" || status === "APPROVED") return "Accepted";
  if (status === "REJECTED") return "Rejected";
  return status;
}

export function renderNotificationBadge(unreadCount: number) {
  return unreadCount > 0 ? "show-red-dot" : "hide-red-dot";
}
