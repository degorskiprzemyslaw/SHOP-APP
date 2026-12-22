import type { components } from '../api/orders';

type Schemas = components['schemas'];

export type OrderItemRequest = Schemas['OrderItemRequest'];
export type CreateOrderRequest = Schemas['CreateOrderRequest'];
export type OrderItemResponse = Schemas['OrderItemResponse'];
export type OrderResponse = Schemas['OrderResponse'];
export type OrderSummaryResponse = Schemas['OrderSummaryResponse'];
export type OrderStatus = OrderResponse['status'];
