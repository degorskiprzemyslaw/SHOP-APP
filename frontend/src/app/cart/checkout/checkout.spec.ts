import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { Checkout } from './checkout';
import { CartService } from '../cart-service';
import type { ProductResponse } from '../../models/product';

const keyboard: ProductResponse = {
  id: 'p-1',
  name: 'Keyboard',
  price: 100,
  stock: 10,
  createdAt: '2026-12-22T10:00:00Z',
  updatedAt: '2026-12-22T10:00:00Z',
};

describe('Checkout', () => {
  let fixture: ComponentFixture<Checkout>;
  let element: HTMLElement;
  let httpMock: HttpTestingController;
  let cart: CartService;
  let router: Router;

  beforeEach(async () => {
    localStorage.clear();

    await TestBed.configureTestingModule({
      imports: [Checkout],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();

    fixture = TestBed.createComponent(Checkout);
    element = fixture.nativeElement as HTMLElement;
    httpMock = TestBed.inject(HttpTestingController);
    cart = TestBed.inject(CartService);
    router = TestBed.inject(Router);
    await fixture.whenStable();
  });

  afterEach(() => {
    httpMock.verify();
  });

  function fillForm(customerId: string): void {
    const input = element.querySelector('input[formControlName="customerId"]') as HTMLInputElement;
    input.value = customerId;
    input.dispatchEvent(new Event('input'));
    (element.querySelector('input[type="checkbox"]') as HTMLInputElement).click();
  }

  function submitForm(): void {
    element.querySelector('form')!.dispatchEvent(new Event('submit'));
  }

  it('should show errors and send nothing when form is empty', async () => {
    // when
    submitForm();
    await fixture.whenStable();

    // then
    httpMock.expectNone('/api/orders');
    expect(element.textContent).toContain('Customer ID is required.');
    expect(element.textContent).toContain('You must accept the terms.');
  });

  it('should place order, clear cart and navigate to order when form is valid', async () => {
    // given
    cart.add(keyboard);
    cart.add(keyboard);
    const navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    fillForm('customer-1');

    // when
    submitForm();
    const req = httpMock.expectOne('/api/orders');
    req.flush({ id: 'o-9', status: 'PENDING' });
    await fixture.whenStable();

    // then
    expect(req.request.body).toEqual({
      customerId: 'customer-1',
      currency: 'PLN',
      items: [{ productId: 'p-1', quantity: 2, unitPrice: 100 }],
    });
    expect(cart.totalCount()).toBe(0);
    expect(localStorage.getItem('customerId')).toBe('customer-1');
    expect(navigate).toHaveBeenCalledWith(['/orders', 'o-9']);
  });

  it('should keep cart and show message when order service fails', async () => {
    // given
    cart.add(keyboard);
    fillForm('customer-1');

    // when
    submitForm();
    httpMock.expectOne('/api/orders').flush(null, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();

    // then
    expect(cart.totalCount()).toBe(1);
    expect(element.textContent).toContain('Could not place the order.');
  });
});
