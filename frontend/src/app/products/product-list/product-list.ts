import { Component, inject, signal } from '@angular/core';
import type { ProductResponse } from '../../models/product';
import { ProductCard } from '../product-card/product-card';
import { CartService } from '../../cart/cart-service';
import { ProductService } from '../product-service';

@Component({
  imports: [ProductCard],
  selector: 'app-product-list',
  styleUrl: './product-list.scss',
  templateUrl: './product-list.html',
})
export class ProductList {

  private readonly cart = inject(CartService);

  private readonly productService = inject(ProductService);
  
  protected readonly products = signal<ProductResponse[]>([]);

  protected onAddToCart(product: ProductResponse): void {
    this.cart.add(product);
  }

  ngOnInit(): void {
  this.productService.getProducts(0, 20).subscribe((page) => {
    this.products.set(page.content);
    });
  } 
}
