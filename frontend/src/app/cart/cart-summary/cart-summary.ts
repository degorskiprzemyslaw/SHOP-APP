import { Component, inject } from '@angular/core';
import { CartService } from '../cart-service';
import { CurrencyPipe } from '@angular/common';
import { Checkout } from '../checkout/checkout';

@Component({
  imports: [CurrencyPipe, Checkout],
  selector: 'app-cart-summary',
  styleUrl: './cart-summary.scss',
  templateUrl: './cart-summary.html',
})
export class CartSummary {
  protected readonly cart = inject(CartService);
}
