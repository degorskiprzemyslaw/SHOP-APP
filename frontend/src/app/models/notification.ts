export interface NotificationResponse {
    readonly id: string;
    readonly orderId: string;
    readonly customerId: string;
    readonly type: string;
    readonly message: string;
    readonly createdAt: string;
}