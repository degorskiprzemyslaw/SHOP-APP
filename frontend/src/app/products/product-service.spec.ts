import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ProductService } from './product-service';
import type { PagedModel } from '../models/page';
import type { ProductResponse } from '../models/product';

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
});
