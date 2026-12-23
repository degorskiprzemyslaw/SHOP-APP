import { Routes } from '@angular/router';
import { ProductList } from './products/product-list/product-list';
import { CartSummary } from './cart/cart-summary/cart-summary';
import { NotFound } from './layout/not-found/not-found';

export const routes: Routes = [
  { path: '', redirectTo: 'products', pathMatch: 'full' },
  { path: 'products', component: ProductList },
  { path: 'cart', component: CartSummary },
  {
    path: 'orders',
    loadComponent: () => import('./orders/order-list/order-list').then((m) => m.OrderList),
  },
  {
    path: 'orders/:id',
    loadComponent: () => import('./orders/order-details/order-details').then((m) => m.OrderDetails),
  },
  {
    path: 'notifications',
    loadComponent: () =>
      import('./notifications/notification-list/notification-list').then((m) => m.NotificationList),
  },
  { path: 'admin', redirectTo: 'admin/products', pathMatch: 'full' },
  {
    path: 'admin/products',
    loadComponent: () =>
      import('./admin/admin-products/admin-products').then((m) => m.AdminProducts),
  },
  { path: '**', component: NotFound },
];
