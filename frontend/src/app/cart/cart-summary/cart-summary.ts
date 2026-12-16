import { Component, inject } from '@angular/core';
import { CartService } from '../cart-service';

@Component({
  imports: [],
  selector: 'app-cart-summary',
  styleUrl: './cart-summary.scss',
  templateUrl: './cart-summary.html',
})
export class CartSummary {
  protected readonly cart = inject(CartService);
}
