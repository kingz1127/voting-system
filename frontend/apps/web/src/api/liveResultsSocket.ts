import { Client, type IMessage, type StompSubscription } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import type { LiveResultsMessage, LiveConnectionStatus } from '@nv/shared';
import { config } from '../constants/config';

/**
 * STOMP-over-SockJS client for the live results feed.
 *
 * Backend gap (api-reference.md): WS is served directly by
 * live-results-service on port 8089, NOT through the gateway. In dev,
 * config.wsBaseUrl = http://localhost:8089. In production this MUST be
 * behind the gateway/ingress with TLS — flagged in the guide.
 *
 * Reconnect policy: exponential backoff, cap at 30s, jittered to avoid
 * thundering herd. Never silently re-emit stale data as fresh — a
 * message received on a NEW connection is fresh; anything cached is
 * tagged with its original updatedAt and the UI shows that.
 */
export interface LiveResultsHandle {
  close: () => void;
  status: () => LiveConnectionStatus;
}

export function connectLiveResults(
  electionCycleId: string,
  officeId: string,
  onMessage: (msg: LiveResultsMessage) => void,
  onStatus: (status: LiveConnectionStatus) => void,
): LiveResultsHandle {
  let currentStatus: LiveConnectionStatus = 'connecting';
  let subscription: StompSubscription | null = null;
  let reconnectAttempt = 0;

  const client = new Client({
    // SockJS wants an HTTP(S) URL. Convert ws:// → http:// for the factory.
    webSocketFactory: () => new SockJS(config.wsBaseUrl.replace(/^ws/, 'http') + '/ws'),
    reconnectDelay: 0, // We manage reconnection ourselves for jitter + backoff.
    heartbeatIncoming: 10_000,
    heartbeatOutgoing: 10_000,
    debug: () => {}, // Set to console.log only when investigating
  });

  function setStatus(next: LiveConnectionStatus) {
    if (currentStatus !== next) {
      currentStatus = next;
      onStatus(next);
    }
  }

  client.onConnect = () => {
    reconnectAttempt = 0;
    setStatus('connected');
    subscription = client.subscribe(
      `/topic/live-results/${electionCycleId}/${officeId}`,
      (frame: IMessage) => {
        try {
          const parsed = JSON.parse(frame.body) as LiveResultsMessage;
          // Validate the minimum shape before calling the handler.
          if (
            typeof parsed.electionCycleId === 'string' &&
            typeof parsed.officeId === 'string' &&
            typeof parsed.candidateId === 'string' &&
            typeof parsed.newCount === 'number' &&
            typeof parsed.updatedAt === 'string'
          ) {
            onMessage(parsed);
          }
        } catch {
          // Malformed message — ignore, do not crash. Logged in dev only.
                    if (import.meta.env.DEV)  {
            // eslint-disable-next-line no-console
            console.warn('[liveResultsSocket] Unparseable message:', frame.body);
          }
        }
      },
    );
  };

  client.onStompError = () => {
    scheduleReconnect();
  };

  client.onWebSocketClose = () => {
    subscription = null;
    scheduleReconnect();
  };

  client.onWebSocketError = () => {
    scheduleReconnect();
  };

  function scheduleReconnect() {
    if (!client.active) return;
    reconnectAttempt += 1;
    setStatus('reconnecting');
    const base = Math.min(30_000, 1000 * Math.pow(2, reconnectAttempt));
    const jitter = Math.floor(Math.random() * Math.min(1000, base * 0.3));
    const delay = base + jitter;
    setTimeout(() => {
      if (client.active) {
        client.activate();
      }
    }, delay);
  }

  setStatus('connecting');
  client.activate();

  return {
    close: () => {
      subscription?.unsubscribe();
      void client.deactivate();
      setStatus('disconnected');
    },
    status: () => currentStatus,
  };
}