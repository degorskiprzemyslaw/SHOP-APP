import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { MatListModule } from '@angular/material/list';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { CustomerService } from '../../customer/customer-service';
import { NotificationService } from '../notification-service';
import type { NotificationResponse } from '../../models/notification';
import type { Page } from '../../models/page';

const PAGE_SIZE = 10;

@Component({
  imports: [DatePipe, RouterLink, MatListModule, MatPaginatorModule],
  selector: 'app-notification-list',
  styleUrl: './notification-list.scss',
  templateUrl: './notification-list.html',
})
export class NotificationList implements OnInit {
  private readonly notificationService = inject(NotificationService);
  protected readonly customer = inject(CustomerService);

  protected readonly notifications = signal<NotificationResponse[]>([]);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly pageInfo = signal<Page | null>(null);
  protected readonly pageSize = signal(PAGE_SIZE);

  ngOnInit(): void {
    this.load(0);
  }

  protected onPage(event: PageEvent): void {
    this.pageSize.set(event.pageSize);
    this.load(event.pageIndex);
  }

  private load(page: number): void {
    const customerId = this.customer.customerId();
    if (!customerId) return;

    this.loading.set(true);
    this.error.set(null);

    this.notificationService.getNotifications(customerId, page, this.pageSize()).subscribe({
      next: (result) => {
        this.notifications.set(result.content);
        this.pageInfo.set(result.page);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('Could not load notifications. Is notification-service running?');
        this.loading.set(false);
      },
    });
  }
}
