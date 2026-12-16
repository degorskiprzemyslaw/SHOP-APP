import { Component, inject } from '@angular/core';
import { CartService } from '../../cart/cart-service';

@Component({
  imports: [],
  selector: 'app-header',
  styleUrl: './header.scss',
  templateUrl: './header.html',
})
export class Header {
  protected readonly cart = inject(CartService);
}
