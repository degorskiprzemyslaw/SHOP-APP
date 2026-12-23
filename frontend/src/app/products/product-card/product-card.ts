import { Component, input, output, computed } from '@angular/core';
import type { ProductResponse } from '../../models/product';
import { MatCardModule } from '@angular/material/card';
import { MatButtonModule } from '@angular/material/button';
import { PricePipe } from '../../shared/price-pipe';

@Component({
  imports: [PricePipe, MatCardModule, MatButtonModule],
  selector: 'app-product-card',
  styleUrl: './product-card.scss',
  templateUrl: './product-card.html',
})
export class ProductCard {
  readonly product = input.required<ProductResponse>();

  protected readonly isOutOfStock = computed(() => this.product().stock === 0);

  readonly addToCart = output<ProductResponse>();

  protected onAddClick(): void {
    this.addToCart.emit(this.product());
  }
}
