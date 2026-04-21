import { Component } from '@angular/core';
import { NotificationInboxExampleComponent } from './notifications/notification-inbox.example.component';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [NotificationInboxExampleComponent],
  template: '<app-notification-inbox-example />',
})
export class AppComponent {}
