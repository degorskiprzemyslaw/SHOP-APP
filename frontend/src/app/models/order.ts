
export type OrderStatus = 'PENDING' | 'CONFIRMED' | 'REJECTED' | 'CANCELLED';


export interface OrderItemRequest {
    productId: string;
    quantity: number;
    unitPrice: number;
}

export interface CreateOrderRequest {
    customerId: string;
    currency: string;
    items: OrderItemRequest[];
}

export interface OrderItemResponse {
    readonly productId: string;
    readonly quantity: number;
    readonly unitPrice: number;
}

export interface OrderResponse {
    readonly id: string;
    readonly customerId: string;
    readonly status: OrderStatus;
    readonly totalAmount: number;
    readonly currency: string;
    readonly items: OrderItemResponse[];
    readonly createdAt: string;
    readonly updatedAt: string;
}

export interface OrderSummaryResponse {
    readonly id: string;
    readonly customerId: string;
    readonly status: OrderStatus;
    readonly totalAmount: number;
    readonly currency: string;
    readonly createdAt: string;
}

