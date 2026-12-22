import { Component, inject } from '@angular/core';
import { CartService } from '../../cart/cart-service';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { LoadingService } from '../../core/loading-service';

@Component({
  imports: [RouterLink, RouterLinkActive],
  selector: 'app-header',
  styleUrl: './header.scss',
  templateUrl: './header.html',
})
export class Header {
  protected readonly cart = inject(CartService);
  protected readonly loading = inject(LoadingService);
}
