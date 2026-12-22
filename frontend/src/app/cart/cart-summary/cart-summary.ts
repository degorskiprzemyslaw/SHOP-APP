import { Component, inject } from '@angular/core';
import { CartService } from '../cart-service';
import { Checkout } from '../checkout/checkout';
import { PricePipe } from '../../shared/price-pipe';

@Component({
  imports: [PricePipe, Checkout],
  selector: 'app-cart-summary',
  styleUrl: './cart-summary.scss',
  templateUrl: './cart-summary.html',
})
export class CartSummary {
  protected readonly cart = inject(CartService);
}
