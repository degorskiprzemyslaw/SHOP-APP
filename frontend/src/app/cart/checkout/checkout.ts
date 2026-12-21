import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { CartService } from '../cart-service';
import { OrderService } from '../../orders/order-service';
import type { CreateOrderRequest } from '../../models/order';

@Component({
  imports: [ReactiveFormsModule],
  selector: 'app-checkout',
  styleUrl: './checkout.scss',
  templateUrl: './checkout.html',
})
export class Checkout {
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly cart = inject(CartService);
  private readonly orderService = inject(OrderService);
  private readonly router = inject(Router);

  protected readonly form = this.fb.group({
    customerId: ['', [Validators.required, Validators.maxLength(64)]],
    acceptTerms: [false, Validators.requiredTrue],
  });

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const { customerId } = this.form.getRawValue();

    const request: CreateOrderRequest = {
      customerId,
      currency: 'PLN',
      items: this.cart.items().map((item) => ({
        productId: item.product.id,
        quantity: item.quantity,
        unitPrice: item.product.price,
      })),
    };

    this.orderService.createOrder(request).subscribe({
      next: (order) => {
        this.cart.clear();
        this.router.navigate(['/orders', order.id]);
      },
    });
  }
}
