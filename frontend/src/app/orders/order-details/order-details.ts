import { Component, inject, input, OnInit, signal } from '@angular/core';
import { OrderService } from '../order-service';
import { OrderResponse } from '../../models/order';
import { HttpErrorResponse } from '@angular/common/http';
import { StatusBadge } from '../status-badge/status-badge';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';

@Component({
  imports: [StatusBadge, CurrencyPipe, DatePipe, RouterLink],
  selector: 'app-order-details',
  styleUrl: './order-details.scss',
  templateUrl: './order-details.html',
})
export class OrderDetails implements OnInit {
  private readonly orderService = inject(OrderService);

  readonly id = input.required<string>();

  protected readonly order = signal<OrderResponse | null>(null);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.loading.set(true);
    this.orderService.getOrder(this.id()).subscribe({
      next: (order) => {
        this.order.set(order);
        this.loading.set(false);
      },
      error: (err: HttpErrorResponse) => {
        this.error.set(err.status === 404 ? 'Order not found.' : 'Could not load the the order.');
        this.loading.set(true);
      },
    });
  }
}
