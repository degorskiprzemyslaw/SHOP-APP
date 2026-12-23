import { TestBed } from '@angular/core/testing';
import { CartService } from './cart-service';
import type { ProductResponse } from '../models/product';

function product(overrides: Partial<ProductResponse> = {}): ProductResponse {
  return {
    id: 'p-1',
    name: 'Keyboard',
    price: 100,
    stock: 10,
    createdAt: '2026-12-22T10:00:00Z',
    updatedAt: '2026-12-22T10:00:00Z',
    ...overrides,
  };
}

describe('CartService', () => {
  let cart: CartService;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    cart = TestBed.inject(CartService);
  });

  it('should add new item with quantity 1 when product is not in cart', () => {
    // given
    const keyboard = product();

    // when
    cart.add(keyboard);

    // then
    expect(cart.items()).toEqual([{ product: keyboard, quantity: 1 }]);
    expect(cart.totalCount()).toBe(1);
  });

  it('should increase quantity when product is already in cart', () => {
    // given
    const keyboard = product();
    cart.add(keyboard);

    // when
    cart.add(keyboard);

    // then
    expect(cart.items()).toHaveLength(1);
    expect(cart.items()[0].quantity).toBe(2);
  });

  it('should not exceed stock when adding product', () => {
    // given
    const cable = product({ stock: 2 });
    cart.add(cable);
    cart.add(cable);

    // when
    cart.add(cable);

    // then
    expect(cart.items()[0].quantity).toBe(2);
  });

  it('should not add product when it is out of stock', () => {
    // given
    const soldOut = product({ stock: 0 });

    // when
    cart.add(soldOut);

    // then
    expect(cart.items()).toHaveLength(0);
    expect(cart.totalCount()).toBe(0);
  });

  it('should calculate total count and amount when cart has several items', () => {
    // given
    const keyboard = product({ id: 'p-1', price: 100 });
    const cable = product({ id: 'p-2', price: 29.99 });

    // when
    cart.add(keyboard);
    cart.add(keyboard);
    cart.add(cable);

    // then
    expect(cart.totalCount()).toBe(3);
    expect(cart.totalAmount()).toBeCloseTo(229.99);
  });

  it('should set quantity when changing quantity', () => {
    // given
    const keyboard = product();
    cart.add(keyboard);

    // when
    cart.changeQuantity(keyboard.id, 5);

    // then
    expect(cart.items()[0].quantity).toBe(5);
  });

  it('should limit quantity to stock when changing quantity', () => {
    // given
    const cable = product({ stock: 3 });
    cart.add(cable);

    // when
    cart.changeQuantity(cable.id, 10);

    // then
    expect(cart.items()[0].quantity).toBe(3);
  });

  it('should remove item when quantity is changed to zero', () => {
    // given
    const keyboard = product();
    cart.add(keyboard);

    // when
    cart.changeQuantity(keyboard.id, 0);

    // then
    expect(cart.items()).toHaveLength(0);
  });

  it('should remove only the given item when removed', () => {
    // given
    const keyboard = product({ id: 'p-1' });
    const cable = product({ id: 'p-2', name: 'Cable' });
    cart.add(keyboard);
    cart.add(cable);

    // when
    cart.remove(keyboard.id);

    // then
    expect(cart.items()).toEqual([{ product: cable, quantity: 1 }]);
  });

  it('should empty cart when cleared', () => {
    // given
    cart.add(product({ id: 'p-1' }));
    cart.add(product({ id: 'p-2' }));

    // when
    cart.clear();

    // then
    expect(cart.items()).toHaveLength(0);
    expect(cart.totalCount()).toBe(0);
    expect(cart.totalAmount()).toBe(0);
  });
});
