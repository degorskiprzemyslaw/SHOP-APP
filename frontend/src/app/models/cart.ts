import type { ProductResponse } from './product';

export interface CartItem {
  readonly product: ProductResponse;
  readonly quantity: number;
}
