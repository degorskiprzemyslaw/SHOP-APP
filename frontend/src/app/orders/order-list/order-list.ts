import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { CustomerService } from '../../customer/customer-service';
import { OrderService } from '../order-service';
import { StatusBadge } from '../status-badge/status-badge';
import type { OrderSummaryResponse } from '../../models/order';
import type { Page } from '../../models/page';

const PAGE_SIZE = 10;

@Component({
  imports: [ReactiveFormsModule, RouterLink, StatusBadge, CurrencyPipe, DatePipe],
  selector: 'app-order-list',
  styleUrl: './order-list.scss',
  templateUrl: './order-list.html',
})
export class OrderList implements OnInit {
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly orderService = inject(OrderService);
  protected readonly customer = inject(CustomerService);

  protected readonly customerControl = this.fb.control(this.customer.customerId() ?? '', [
    Validators.required,
    Validators.maxLength(64),
  ]);

  protected readonly orders = signal<OrderSummaryResponse[]>([]);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly pageInfo = signal<Page | null>(null);

  protected readonly hasPrevious = computed(() => {
    const info = this.pageInfo();
    return info !== null && info.number > 0;
  });

  protected readonly hasNext = computed(() => {
    const info = this.pageInfo();
    return info !== null && info.number < info.totalPages - 1;
  });

  ngOnInit(): void {
    if (this.customer.customerId()) {
      this.load(0);
    }
  }

  protected showOrders(): void {
    if (this.customerControl.invalid) return;
    this.customer.setCustomer(this.customerControl.value.trim());
    this.load(0);
  }

  protected previousPage(): void {
    const info = this.pageInfo();
    if (info === null || !this.hasPrevious()) return;
    this.load(info.number - 1);
  }

  protected nextPage(): void {
    const info = this.pageInfo();
    if (info === null || !this.hasNext()) return;
    this.load(info.number + 1);
  }

  private load(page: number): void {
    const customerId = this.customer.customerId();
    if (!customerId) return;

    this.loading.set(true);
    this.error.set(null);

    this.orderService.getOrders(customerId, page, PAGE_SIZE).subscribe({
      next: (result) => {
        this.orders.set(result.content);
        this.pageInfo.set(result.page);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('Could not load orders. Is order-service running?');
        this.loading.set(false);
      },
    });
  }
}
