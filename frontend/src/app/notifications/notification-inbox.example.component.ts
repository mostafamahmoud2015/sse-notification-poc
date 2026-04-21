import { Component, inject, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { NotificationPayload, NotificationSseService } from './notification-sse.service';

/**
 * Example wiring: replace API base URL and token retrieval with your auth layer (interceptor, store, etc.).
 */
@Component({
  selector: 'app-notification-inbox-example',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="inbox">
      <p>Unread: {{ unread$ | async }}</p>
      <ul>
        <li *ngFor="let n of notifications$ | async">
          <strong>{{ n.title }}</strong> — {{ n.message }} <small>(#{{ n.id }})</small>
        </li>
      </ul>
    </div>
  `,
})
export class NotificationInboxExampleComponent implements OnInit, OnDestroy {
  private readonly sse = inject(NotificationSseService);

  readonly notifications$ = this.sse.notifications$;
  readonly unread$ = this.sse.unreadCount$;

  /** Use the API Gateway (be.cmd); stream is proxied to backend :8099. */
  private readonly apiBase = 'http://localhost:8081';

  ngOnInit(): void {
    const token = sessionStorage.getItem('access_token') ?? '';
    this.sse.connect(this.apiBase, token);
  }

  ngOnDestroy(): void {
    this.sse.disconnect();
  }

  trackById(_: number, n: NotificationPayload): number {
    return n.id;
  }
}
