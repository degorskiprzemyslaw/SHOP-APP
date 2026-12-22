import { Component, computed, input } from '@angular/core';
import type { OrderStatus } from '../../models/order';

@Component({
  imports: [],
  selector: 'app-status-badge',
  styleUrl: './status-badge.scss',
  templateUrl: './status-badge.html',
})
export class StatusBadge {
  readonly status = input.required<OrderStatus>();

  protected readonly label = computed(() => {
    const status = this.status();
    switch (status) {
      case 'PENDING':
        return 'Pending';
      case 'CONFIRMED':
        return 'Confirmed';
      case 'REJECTED':
        return 'Rejected';
      case 'CANCELLED':
        return 'Cancelled';

      default: {
        const unreachable: never = status;
        return unreachable;
      }
    }
  });
}
