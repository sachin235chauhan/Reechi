/**
 * Internal event names published on Redis. Clients never see these strings;
 * the gateway re-encodes them into the public WS protocol before broadcast.
 */
export const ROOM_CHANNEL_PREFIX = 'room:';

export const ROOM_EVENT = {
  MEMBER_JOINED: 'room.member.joined',
  MEMBER_LEFT: 'room.member.left',
  CHAT: 'chat.broadcast',
  GIFT: 'gift.broadcast',
  KICKED: 'system.kicked',
} as const;

export type RoomEventName = (typeof ROOM_EVENT)[keyof typeof ROOM_EVENT];

export interface RoomEventEnvelope<T = unknown> {
  e: RoomEventName;
  roomId: string;
  payload: T;
  /** Redis-side timestamp; gateway echoes this to clients for clock skew correction. */
  ts: number;
}

export const roomChannel = (roomId: string): string => `${ROOM_CHANNEL_PREFIX}${roomId}`;
