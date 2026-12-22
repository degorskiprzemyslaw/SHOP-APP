import { Component, computed, DestroyRef, inject, input, OnInit, signal } from '@angular/core';
import { OrderService } from '../order-service';
import type { OrderResponse } from '../../models/order';
import { HttpErrorResponse } from '@angular/common/http';
import { StatusBadge } from '../status-badge/status-badge';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { switchMap, takeWhile, timer } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { PricePipe } from '../../shared/price-pipe';

@Component({
  imports: [StatusBadge, PricePipe, DatePipe, RouterLink],
  selector: 'app-order-details',
  styleUrl: './order-details.scss',
  templateUrl: './order-details.html',
})
export class OrderDetails implements OnInit {
  private readonly orderService = inject(OrderService);
  private readonly destroyRef = inject(DestroyRef);

  readonly id = input.required<string>();

  protected readonly order = signal<OrderResponse | null>(null);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly cancelling = signal(false);
  protected readonly cancelError = signal<string | null>(null);

  protected readonly canCancel = computed(() => {
    const order = this.order();
    return order !== null && (order.status === 'PENDING' || order.status === 'CONFIRMED');
  });

  ngOnInit(): void {
    this.loading.set(true);
    timer(0, 1000)
      .pipe(
        switchMap(() => this.orderService.getOrder(this.id())),
        takeWhile((order) => order.status === 'PENDING', true),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (order) => {
          this.order.set(order);
          this.loading.set(false);
        },
        error: (err: HttpErrorResponse) => {
          this.error.set(err.status === 404 ? 'Order not found.' : 'Could not load the order.');
          this.loading.set(false);
        },
      });
  }

  protected cancel(): void {
    this.cancelling.set(true);
    this.cancelError.set(null);

    this.orderService.cancelOrder(this.id()).subscribe({
      next: (order) => {
        this.order.set(order);
        this.cancelling.set(false);
      },
      error: (err: HttpErrorResponse) => {
        this.cancelError.set(
          err.status === 409
            ? 'This order can no longer be cancelled.'
            : 'Could not cancel the order.',
        );
        this.cancelling.set(false);
      },
    });
  }
}
