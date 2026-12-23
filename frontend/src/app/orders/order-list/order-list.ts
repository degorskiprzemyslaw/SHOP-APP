import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { MatTableModule } from '@angular/material/table';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatButtonModule } from '@angular/material/button';
import { CustomerService } from '../../customer/customer-service';
import { OrderService } from '../order-service';
import { StatusBadge } from '../status-badge/status-badge';
import type { OrderSummaryResponse } from '../../models/order';
import type { Page } from '../../models/page';
import { PricePipe } from '../../shared/price-pipe';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

const PAGE_SIZE = 10;

@Component({
  imports: [
    ReactiveFormsModule,
    RouterLink,
    StatusBadge,
    PricePipe,
    DatePipe,
    MatTableModule,
    MatPaginatorModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
  ],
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
  ]);

  protected readonly columns = ['placed', 'status', 'total', 'details'];

  protected readonly orders = signal<OrderSummaryResponse[]>([]);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly pageInfo = signal<Page | null>(null);
  protected readonly pageSize = signal(PAGE_SIZE);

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

  protected onPage(event: PageEvent): void {
    this.pageSize.set(event.pageSize);
    this.load(event.pageIndex);
  }

  private load(page: number): void {
    const customerId = this.customer.customerId();
    if (!customerId) return;

    this.loading.set(true);
    this.error.set(null);

    this.orderService.getOrders(customerId, page, this.pageSize()).subscribe({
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
