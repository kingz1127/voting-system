import { Client, type IMessage, type StompSubscription } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import type { LiveResultsMessage, LiveConnectionStatus } from '@nv/shared';
import { config } from '../constants/config';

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
          const parsed = JSON.parse(frame.body) as LiveResultsMessage;
          if (
            typeof parsed.candidateId === 'string' &&
            typeof parsed.newCount === 'number' &&
            typeof parsed.updatedAt === 'string'
          ) {
            onMessage(parsed);
          }
        } catch {
          // ignore
        }
      },
    );
  };

  client.onStompError = () => scheduleReconnect();
  client.onWebSocketClose = () => { subscription = null; scheduleReconnect(); };
  client.onWebSocketError = () => scheduleReconnect();

  function scheduleReconnect() {
    if (!client.active) return;
    reconnectAttempt += 1;
    setStatus('reconnecting');
    const base = Math.min(30_000, 1000 * Math.pow(2, reconnectAttempt));
    const jitter = Math.floor(Math.random() * Math.min(1000, base * 0.3));
    setTimeout(() => {
      if (client.active) client.activate();
    }, base + jitter);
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