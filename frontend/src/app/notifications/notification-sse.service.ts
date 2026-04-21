import { Injectable, NgZone, OnDestroy } from '@angular/core';
import { BehaviorSubject, Subject, timer, takeUntil } from 'rxjs';

/**
 * Inbox state comes from the SSE connection only:
 * - {@code snapshot} — first event: full list + unread count (pushed by the backend).
 * - {@code notification} — each new row after that.
 * Native EventSource cannot send Authorization; use {@code ?access_token=} on the stream URL (backend bridges to Bearer).
 */
export interface NotificationPayload {
  id: number;
  title: string;
  message: string;
  createdAt: string;
  referenceType?: string | null;
  referenceId?: number | null;
}

export interface SnapshotPayload {
  notifications: NotificationPayload[];
  unreadCount: number;
}

@Injectable({ providedIn: 'root' })
export class NotificationSseService implements OnDestroy {
  private readonly seenIds = new Set<number>();
  private eventSource?: EventSource;
  private reconnectAttempt = 0;
  private readonly destroy$ = new Subject<void>();
  private stopped = false;

  readonly notifications$ = new BehaviorSubject<NotificationPayload[]>([]);
  readonly unreadCount$ = new BehaviorSubject<number>(0);

  constructor(private readonly zone: NgZone) {}

  /** Opens the SSE stream; inbox data arrives via {@code snapshot} and {@code notification} events only. */
  connect(apiBaseUrl: string, accessToken: string): void {
    this.disconnect();
    const url = `${apiBaseUrl}/api/notifications/stream?access_token=${encodeURIComponent(accessToken)}`;
    this.eventSource = new EventSource(url);
    this.wireHandlers(this.eventSource, apiBaseUrl, accessToken);
  }

  disconnect(): void {
    this.eventSource?.close();
    this.eventSource = undefined;
    this.reconnectAttempt = 0;
  }

  ngOnDestroy(): void {
    this.stopped = true;
    this.destroy$.next();
    this.destroy$.complete();
    this.disconnect();
  }

  private wireHandlers(es: EventSource, apiBaseUrl: string, accessToken: string): void {
    es.onopen = () => {
      this.reconnectAttempt = 0;
    };

    es.addEventListener('snapshot', (event: MessageEvent<string>) => {
      this.zone.run(() => {
        const payload = JSON.parse(event.data) as SnapshotPayload;
        this.seenIds.clear();
        for (const r of payload.notifications) {
          this.seenIds.add(r.id);
        }
        this.notifications$.next(payload.notifications);
        this.unreadCount$.next(payload.unreadCount);
      });
    });

    es.addEventListener('notification', (event: MessageEvent<string>) => {
      this.zone.run(() => {
        const payload = JSON.parse(event.data) as NotificationPayload;
        if (this.seenIds.has(payload.id)) {
          return;
        }
        this.seenIds.add(payload.id);
        const current = this.notifications$.value;
        this.notifications$.next([payload, ...current]);
        this.unreadCount$.next(this.unreadCount$.value + 1);
      });
    });

    es.onerror = () => {
      es.close();
      this.scheduleReconnect(apiBaseUrl, accessToken);
    };
  }

  private scheduleReconnect(apiBaseUrl: string, accessToken: string): void {
    const delay = Math.min(30_000, 1000 * Math.pow(2, this.reconnectAttempt++));
    timer(delay)
      .pipe(takeUntil(this.destroy$))
      .subscribe(() => {
        if (this.stopped) {
          return;
        }
        this.connect(apiBaseUrl, accessToken);
      });
  }
}
