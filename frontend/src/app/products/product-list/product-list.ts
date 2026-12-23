import { Component, inject, OnInit, signal } from '@angular/core';
import type { ProductResponse } from '../../models/product';
import { ProductCard } from '../product-card/product-card';
import { CartService } from '../../cart/cart-service';
import { ProductService } from '../product-service';
import type { Page } from '../../models/page';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';

const PAGE_SIZE = 20;

@Component({
  imports: [ProductCard, MatPaginatorModule],
  selector: 'app-product-list',
  styleUrl: './product-list.scss',
  templateUrl: './product-list.html',
})
export class ProductList implements OnInit {
  private readonly cart = inject(CartService);

  private readonly productService = inject(ProductService);

  protected readonly products = signal<ProductResponse[]>([]);

  protected readonly loading = signal(false);

  protected readonly error = signal<string | null>(null);

  protected readonly pageInfo = signal<Page | null>(null);

  protected readonly pageSize = signal(PAGE_SIZE);

  ngOnInit(): void {
    this.load(0);
  }

  protected onPage(event: PageEvent): void {
    this.pageSize.set(event.pageSize);
    this.load(event.pageIndex);
  }

  protected onAddToCart(product: ProductResponse): void {
    this.cart.add(product);
  }

  private load(page: number): void {
    this.loading.set(true);
    this.error.set(null);

    this.productService.getProducts(page, this.pageSize()).subscribe({
      next: (result) => {
        this.products.set(result.content);
        this.pageInfo.set(result.page);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('Could not load products. Is inventory-service running?');
        this.loading.set(false);
      },
    });
  }
}
