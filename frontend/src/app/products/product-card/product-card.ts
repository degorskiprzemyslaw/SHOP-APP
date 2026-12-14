import { Component, input, output } from '@angular/core';
import type { ProductResponse } from '../../models/product';

@Component({
  imports: [],
  selector: 'app-product-card',
  styleUrl: './product-card.scss',
  templateUrl: './product-card.html',
})
export class ProductCard {

  readonly product = input.required<ProductResponse>();

  readonly addToCart = output<ProductResponse>();

  protected onAddClick(): void {
    this.addToCart.emit(this.product());
  }
}
