import { Client, type IMessage, type StompSubscription } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import { config } from '../constants/config';
import type { LiveMessage } from './types.live';

export type SocketStatus = 'connecting' | 'connected' | 'reconnecting' | 'disconnected';

export interface LiveSocketHandle {
  close: () => void;
}

/**
 * STOMP over SockJS to live-results-service. Subscribes to the race topic AND
 * the cycle topic (the cycle topic carries "wiped" when an election is
 * force-closed). Replaces api/liveResultsSocket.ts, whose message check
 * ({candidateId,newCount}) never matched what the server really sends.
 * Gives up after `maxReconnects` so a missing server is not hammered forever.
 */
export function connectLiveSocket(
  electionCycleId: string,
  officeId: string,
  onMessage: (msg: LiveMessage) => void,
  onStatus: (s: SocketStatus) => void,
  maxReconnects = 4,
): LiveSocketHandle {
  let status: SocketStatus = 'connecting';
  let subs: StompSubscription[] = [];
  let attempt = 0;
  let timer: ReturnType<typeof setTimeout> | null = null;
  let closed = false;

  const client = new Client({
    webSocketFactory: () => new SockJS(config.wsBaseUrl.replace(/^ws/, 'http') + '/ws'),
    reconnectDelay: 0,
    heartbeatIncoming: 10_000,
    heartbeatOutgoing: 10_000,
    debug: () => {},
  });

  const set = (s: SocketStatus) => {
    if (status !== s) {
      status = s;
      onStatus(s);
    }
  };

  const handle = (frame: IMessage) => {
    try {
      const parsed = JSON.parse(frame.body) as LiveMessage;
      if (parsed && typeof parsed.electionCycleId === 'string') onMessage(parsed);
    } catch {
      // ignore malformed frames
    }
  };

  client.onConnect = () => {
    attempt = 0;
    set('connected');
    subs = [
      client.subscribe(`/topic/live-results/${electionCycleId}/${officeId}`, handle),
      client.subscribe(`/topic/live-results/${electionCycleId}`, handle),
    ];
  };

  const retry = () => {
    if (closed) return;
    subs = [];
    attempt += 1;
    if (attempt > maxReconnects) {
      set('disconnected');
      return;
    }
    set('reconnecting');
    const base = Math.min(30_000, 1000 * Math.pow(2, attempt));
    timer = setTimeout(() => {
      if (!closed) client.activate();
    }, base + Math.floor(Math.random() * 500));
  };

  client.onStompError = retry;
  client.onWebSocketClose = retry;
  client.onWebSocketError = retry;

  set('connecting');
  client.activate();

  return {
    close: () => {
      closed = true;
      if (timer) clearTimeout(timer);
      subs.forEach((s) => s.unsubscribe());
      void client.deactivate();
      set('disconnected');
    },
  };
}
