import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import type { Observable } from 'rxjs';
import type { CreateOrderRequest, OrderResponse, OrderSummaryResponse } from '../models/order';
import type { PagedModel } from '../models/page';

@Injectable({ providedIn: 'root' })
export class OrderService {
  private readonly http = inject(HttpClient);

  createOrder(request: CreateOrderRequest): Observable<OrderResponse> {
    return this.http.post<OrderResponse>('/api/orders', request);
  }

  getOrder(id: string): Observable<OrderResponse> {
    return this.http.get<OrderResponse>(`/api/orders/${id}`);
  }

  cancelOrder(id: string): Observable<OrderResponse> {
    return this.http.post<OrderResponse>(`/api/orders/${id}/cancel`, {});
  }

  getOrders(
    customerId: string,
    page: number,
    size: number,
  ): Observable<PagedModel<OrderSummaryResponse>> {
    return this.http.get<PagedModel<OrderSummaryResponse>>('/api/orders', {
      params: { customerId, page, size },
    });
  }
}
