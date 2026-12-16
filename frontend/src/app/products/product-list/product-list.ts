import { Component, signal, inject } from '@angular/core';
import type { ProductResponse } from '../../models/product';
import { ProductCard } from '../product-card/product-card';
import { CartService } from '../../cart/cart-service';

@Component({
  imports: [ProductCard],
  selector: 'app-product-list',
  styleUrl: './product-list.scss',
  templateUrl: './product-list.html',
})
export class ProductList {
  protected readonly products: ProductResponse[] = [
    {
      id: '1',
      name: 'Laptop',
      stock: 10,
      createdAt: '2026-12-13T10:00:00Z',
      updatedAt: '2026-12-13T10:00:00Z',
    },
    {
      id: '2',
      name: 'Keyboard',
      stock: 0,
      createdAt: '2026-12-13T10:00:00Z',
      updatedAt: '2026-12-13T10:00:00Z',
    },
    {
      id: '3',
      name: 'Mouse',
      stock: 6,
      createdAt: '2026-12-13T10:00:00Z',
      updatedAt: '2026-12-13T10:00:00Z',
    },
  ];

  private readonly cart = inject(CartService);

  protected onAddToCart(product: ProductResponse): void {
    this.cart.add(product);
  }
}
