import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { Header } from './layout/header/header';
import { ProductList } from './products/product-list/product-list';
import { CartSummary } from './cart/cart-summary/cart-summary';

@Component({
  imports: [RouterOutlet, Header, ProductList, CartSummary],
  selector: 'app-root',
  styleUrl: './app.scss',
  templateUrl: './app.html',
})
export class App {}
