import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import type { Observable } from 'rxjs';
import type { PagedModel } from '../models/page';
import type { CreateProductRequest, ProductResponse, UpdateStockRequest } from '../models/product';

@Injectable({ providedIn: 'root' })
export class ProductService {
  private readonly http = inject(HttpClient);

  getProducts(page: number, size: number): Observable<PagedModel<ProductResponse>> {
    return this.http.get<PagedModel<ProductResponse>>('/api/products', {
      params: { page, size },
    });
  }

  createProduct(request: CreateProductRequest): Observable<ProductResponse> {
    return this.http.post<ProductResponse>('/api/products', request);
  }

  updateStock(id: string, request: UpdateStockRequest): Observable<ProductResponse> {
    return this.http.put<ProductResponse>(`/api/products/${id}/stock`, request);
  }
}
