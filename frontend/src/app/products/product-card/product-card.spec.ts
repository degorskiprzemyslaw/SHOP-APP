import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ProductCard } from './product-card';
import type { ProductResponse } from '../../models/product';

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

describe('ProductCard', () => {
  let fixture: ComponentFixture<ProductCard>;
  let element: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ProductCard],
    }).compileComponents();

    fixture = TestBed.createComponent(ProductCard);
    element = fixture.nativeElement as HTMLElement;
  });

  it('should show name, stock and price of product', async () => {
    // given
    fixture.componentRef.setInput('product', product());

    // when
    await fixture.whenStable();

    // then
    expect(element.textContent).toContain('Keyboard');
    expect(element.textContent).toContain('In stock: 10');
    expect(element.textContent).toContain('PLN 100.00');
  });

  it('should disable button and show label when product is out of stock', async () => {
    // given
    fixture.componentRef.setInput('product', product({ stock: 0 }));

    // when
    await fixture.whenStable();

    // then
    expect(element.querySelector('button')!.disabled).toBe(true);
    expect(element.textContent).toContain('Out of stock');
  });

  it('should emit product when add to cart button is clicked', async () => {
    // given
    const keyboard = product();
    fixture.componentRef.setInput('product', keyboard);
    await fixture.whenStable();

    let emitted: ProductResponse | undefined;
    fixture.componentInstance.addToCart.subscribe((value) => (emitted = value));

    // when
    element.querySelector('button')!.click();

    // then
    expect(emitted).toEqual(keyboard);
  });
});
