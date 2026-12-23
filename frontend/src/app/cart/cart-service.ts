import { Injectable, computed, signal } from '@angular/core';
import type { CartItem } from '../models/cart';
import type { ProductResponse } from '../models/product';

@Injectable({ providedIn: 'root' })
export class CartService {
  private readonly _items = signal<CartItem[]>([]);
  readonly items = this._items.asReadonly();

  readonly totalCount = computed(() => this._items().reduce((sum, item) => sum + item.quantity, 0));

  readonly totalAmount = computed(() =>
    this._items().reduce((sum, item) => sum + item.product.price * item.quantity, 0),
  );

  add(product: ProductResponse): void {
    const items = this._items();
    const existing = items.find((item) => item.product.id === product.id);

    if (!existing) {
      if (product.stock < 1) return;
      this._items.set([...items, { product, quantity: 1 }]);
      return;
    }

    if (existing.quantity >= product.stock) return;

    this._items.set(
      items.map((item) =>
        item.product.id === product.id ? { ...item, quantity: item.quantity + 1 } : item,
      ),
    );
  }

  changeQuantity(productId: string, quantity: number): void {
    if (quantity <= 0) {
      this.remove(productId);
      return;
    }

    this._items.set(
      this._items().map((item) =>
        item.product.id === productId
          ? { ...item, quantity: Math.min(quantity, item.product.stock) }
          : item,
      ),
    );
  }

  remove(productId: string): void {
    this._items.update((items) => items.filter((item) => item.product.id !== productId));
  }

  clear(): void {
    this._items.set([]);
  }
}
