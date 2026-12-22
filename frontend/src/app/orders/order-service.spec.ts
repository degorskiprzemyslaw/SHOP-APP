import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { OrderService } from './order-service';
import type { CreateOrderRequest, OrderResponse } from '../models/order';

function order(overrides: Partial<OrderResponse> = {}): OrderResponse {
  return {
    id: 'o-1',
    customerId: 'customer-1',
    status: 'PENDING',
    totalAmount: 200,
    currency: 'PLN',
    items: [{ productId: 'p-1', quantity: 2, unitPrice: 100 }],
    createdAt: '2026-12-22T10:00:00Z',
    updatedAt: '2026-12-22T10:00:00Z',
    ...overrides,
  };
}

describe('OrderService', () => {
  let service: OrderService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(OrderService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('should post request body when creating order', () => {
    // given
    const request: CreateOrderRequest = {
      customerId: 'customer-1',
      currency: 'PLN',
      items: [{ productId: 'p-1', quantity: 2, unitPrice: 100 }],
    };
    let result: OrderResponse | undefined;

    // when
    service.createOrder(request).subscribe((created) => (result = created));

    // then
    const req = httpMock.expectOne('/api/orders');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(request);

    req.flush(order());
    expect(result?.status).toBe('PENDING');
  });

  it('should request order by id when getting order', () => {
    // when
    service.getOrder('o-1').subscribe();

    // then
    const req = httpMock.expectOne('/api/orders/o-1');
    expect(req.request.method).toBe('GET');
    req.flush(order());
  });

  it('should post to cancel endpoint when cancelling order', () => {
    // given
    let result: OrderResponse | undefined;

    // when
    service.cancelOrder('o-1').subscribe((cancelled) => (result = cancelled));

    // then
    const req = httpMock.expectOne('/api/orders/o-1/cancel');
    expect(req.request.method).toBe('POST');

    req.flush(order({ status: 'CANCELLED' }));
    expect(result?.status).toBe('CANCELLED');
  });

  it('should send customer id with paging when getting orders', () => {
    // when
    service.getOrders('customer-2', 0, 10).subscribe();

    // then
    const req = httpMock.expectOne((request) => request.url === '/api/orders');
    expect(req.request.method).toBe('GET');
    expect(req.request.params.get('customerId')).toBe('customer-2');
    expect(req.request.params.get('page')).toBe('0');
    expect(req.request.params.get('size')).toBe('10');
    req.flush({ content: [], page: { size: 10, number: 0, totalElements: 0, totalPages: 0 } });
  });

  it('should pass error to subscriber when order is not found', () => {
    // given
    let error: HttpErrorResponse | undefined;

    // when
    service.getOrder('missing').subscribe({ error: (err: HttpErrorResponse) => (error = err) });

    // then
    httpMock.expectOne('/api/orders/missing').flush(null, { status: 404, statusText: 'Not Found' });
    expect(error?.status).toBe(404);
  });
});
