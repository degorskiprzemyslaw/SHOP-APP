import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ProductService } from './product-service';
import type { PagedModel } from '../models/page';
import type { CreateProductRequest, ProductResponse } from '../models/product';

describe('ProductService', () => {
  let service: ProductService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ProductService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('should request products with page and size params when getting products', () => {
    // given
    const response: PagedModel<ProductResponse> = {
      content: [],
      page: { size: 20, number: 1, totalElements: 0, totalPages: 0 },
    };
    let result: PagedModel<ProductResponse> | undefined;

    // when
    service.getProducts(1, 20).subscribe((page) => (result = page));

    // then
    const req = httpMock.expectOne((request) => request.url === '/api/products');
    expect(req.request.method).toBe('GET');
    expect(req.request.params.get('page')).toBe('1');
    expect(req.request.params.get('size')).toBe('20');

    req.flush(response);
    expect(result).toEqual(response);
  });

  it('should post the request when creating a product', () => {
    // given
    const request: CreateProductRequest = { name: 'Mug', price: 19.99, stock: 5 };
    const created: ProductResponse = {
      id: 'p-1',
      ...request,
      createdAt: '2026-12-22T10:00:00Z',
      updatedAt: '2026-12-22T10:00:00Z',
    };
    let result: ProductResponse | undefined;

    // when
    service.createProduct(request).subscribe((product) => (result = product));

    // then
    const req = httpMock.expectOne('/api/products');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(request);

    req.flush(created);
    expect(result).toEqual(created);
  });

  it('should put the new stock to the product stock url when updating stock', () => {
    // given
    const updated: ProductResponse = {
      id: 'p-1',
      name: 'Mug',
      price: 19.99,
      stock: 12,
      createdAt: '2026-12-22T10:00:00Z',
      updatedAt: '2026-12-22T11:00:00Z',
    };
    let result: ProductResponse | undefined;

    // when
    service.updateStock('p-1', { stock: 12 }).subscribe((product) => (result = product));

    // then
    const req = httpMock.expectOne('/api/products/p-1/stock');
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ stock: 12 });

    req.flush(updated);
    expect(result).toEqual(updated);
  });
});
