import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import type { Observable } from 'rxjs';
import type { NotificationResponse } from '../models/notification';
import type { PagedModel } from '../models/page';

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly http = inject(HttpClient);

  getNotifications(
    customerId: string,
    page: number,
    size: number,
  ): Observable<PagedModel<NotificationResponse>> {
    return this.http.get<PagedModel<NotificationResponse>>('/api/notifications', {
      params: { customerId, page, size },
    });
  }
}
