import { Component, inject } from '@angular/core';
import { CartService } from '../cart-service';
import { CurrencyPipe } from '@angular/common';

@Component({
  imports: [CurrencyPipe],
  selector: 'app-cart-summary',
  styleUrl: './cart-summary.scss',
  templateUrl: './cart-summary.html',
})
export class CartSummary {
  protected readonly cart = inject(CartService);
}
