import { Client, type IMessage, type StompSubscription } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import type { LiveResultsMessage, LiveConnectionStatus } from '@nv/shared';
import { config } from '../constants/config';

export interface LiveResultsHandle {
  close: () => void;
  status: () => LiveConnectionStatus;
}

export interface LiveResultsSocketUpdate {
  resultsVisible: boolean;
  message?: string;
  entries: LiveResultsMessage[];
}

interface RawLiveSocketPayload {
  electionCycleId?: unknown;
  officeId?: unknown;
  candidates?: Array<{ candidateId?: unknown; count?: unknown }>;
  chainHash?: unknown;
  currentHash?: unknown;
  updatedAt?: unknown;
  resultsVisible?: unknown;
  message?: unknown;
  // Legacy single-candidate fallback
  candidateId?: unknown;
  newCount?: unknown;
}

function parseSocketPayload(raw: RawLiveSocketPayload): LiveResultsSocketUpdate | null {
  if (
    typeof raw.electionCycleId !== 'string' ||
    typeof raw.officeId !== 'string' ||
    typeof raw.updatedAt !== 'string'
  ) {
    return null;
  }

  if (raw.resultsVisible === false) {
    return {
      resultsVisible: false,
      message:
        typeof raw.message === 'string'
          ? raw.message
          : 'Results will be published when the election closes',
      entries: [],
    };
  }

  const currentHash =
    typeof raw.currentHash === 'string'
      ? raw.currentHash
      : typeof raw.chainHash === 'string'
      ? raw.chainHash
      : '';

  if (Array.isArray(raw.candidates)) {
    const entries: LiveResultsMessage[] = [];
    for (const c of raw.candidates) {
      if (typeof c?.candidateId === 'string' && typeof c?.count === 'number') {
        entries.push({
          electionCycleId: raw.electionCycleId,
          officeId: raw.officeId,
          candidateId: c.candidateId,
          newCount: c.count,
          currentHash,
          updatedAt: raw.updatedAt,
        });
      }
    }
    return { resultsVisible: true, entries };
  }

  if (typeof raw.candidateId === 'string' && typeof raw.newCount === 'number') {
    return {
      resultsVisible: true,
      entries: [
        {
          electionCycleId: raw.electionCycleId,
          officeId: raw.officeId,
          candidateId: raw.candidateId,
          newCount: raw.newCount,
          currentHash,
          updatedAt: raw.updatedAt,
        },
      ],
    };
  }

  return null;
}

export function connectLiveResults(
  electionCycleId: string,
  officeId: string,
  onUpdate: (update: LiveResultsSocketUpdate) => void,
  onStatus: (status: LiveConnectionStatus) => void,
): LiveResultsHandle {
  let currentStatus: LiveConnectionStatus = 'connecting';
  let subscription: StompSubscription | null = null;
  let reconnectAttempt = 0;
  let reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  let closed = false;

  const client = new Client({
    webSocketFactory: () => new SockJS(config.wsBaseUrl.replace(/^ws/, 'http') + '/ws'),
    reconnectDelay: 0,
    heartbeatIncoming: 10_000,
    heartbeatOutgoing: 10_000,
    debug: () => {},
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
          const parsed = JSON.parse(frame.body) as RawLiveSocketPayload;
          const update = parseSocketPayload(parsed);
          if (update) {
            onUpdate(update);
          }
        } catch {
          if ((globalThis as { __DEV__?: boolean }).__DEV__) {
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
    if (closed || !client.active) return;
    if (reconnectTimer) return;
    reconnectAttempt += 1;
    setStatus('reconnecting');
    const base = Math.min(30_000, 1000 * Math.pow(2, reconnectAttempt));
    const jitter = Math.floor(Math.random() * Math.min(1000, base * 0.3));
    reconnectTimer = setTimeout(() => {
      reconnectTimer = null;
      if (!closed && client.active) {
        client.activate();
      }
    }, base + jitter);
  }

  setStatus('connecting');
  client.activate();

  return {
    close: () => {
      closed = true;
      if (reconnectTimer) {
        clearTimeout(reconnectTimer);
        reconnectTimer = null;
      }
      subscription?.unsubscribe();
      void client.deactivate();
      setStatus('disconnected');
    },
    status: () => currentStatus,
  };
}
