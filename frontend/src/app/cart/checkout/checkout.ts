import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { CartService } from '../cart-service';
import { OrderService } from '../../orders/order-service';
import type { CreateOrderRequest } from '../../models/order';
import { HttpErrorResponse } from '@angular/common/http';
import { CustomerService } from '../../customer/customer-service';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatButtonModule } from '@angular/material/button';

@Component({
  imports: [
    ReactiveFormsModule,
    MatFormFieldModule,
    MatInputModule,
    MatCheckboxModule,
    MatButtonModule,
  ],
  selector: 'app-checkout',
  styleUrl: './checkout.scss',
  templateUrl: './checkout.html',
})
export class Checkout {
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly cart = inject(CartService);
  private readonly orderService = inject(OrderService);
  private readonly router = inject(Router);
  private readonly customer = inject(CustomerService);

  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

  protected readonly form = this.fb.group({
    customerId: [this.customer.customerId() ?? '', [Validators.required, Validators.maxLength(64)]],
    acceptTerms: [false, Validators.requiredTrue],
  });

  protected submit(): void {
    if (this.submitting()) return;

    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitting.set(true);
    this.errorMessage.set(null);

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
        this.submitting.set(false);
        this.customer.setCustomer(customerId);
        this.cart.clear();
        this.router.navigate(['/orders', order.id]);
      },
      error: (err: HttpErrorResponse) => {
        this.submitting.set(false);
        this.errorMessage.set(
          err.status === 0
            ? 'Order service is not responding. Please try again later.'
            : 'Could not place the order. Please try again.',
        );
      },
    });
  }
}
