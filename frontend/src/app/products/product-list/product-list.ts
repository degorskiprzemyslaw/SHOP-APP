import { Component, computed, inject, signal } from '@angular/core';
import type { ProductResponse } from '../../models/product';
import { ProductCard } from '../product-card/product-card';
import { CartService } from '../../cart/cart-service';
import { ProductService } from '../product-service';
import type { Page } from '../../models/page';

const PAGE_SIZE = 2;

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

  protected readonly loading = signal(false);

  protected readonly error = signal<string | null>(null);

  protected readonly pageInfo = signal<Page | null>(null);

  protected onAddToCart(product: ProductResponse): void {
    this.cart.add(product);
  }

  ngOnInit(): void {
    this.load(0);
  }

  private load(page: number): void {
    this.loading.set(true);
    this.error.set(null);

    this.productService.getProducts(page, PAGE_SIZE).subscribe({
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

  protected readonly hasPrevious = computed(() => {
    const info = this.pageInfo();
    return info !== null && info.number > 0;
  });

  protected readonly hasNext = computed(() => {
    const info = this.pageInfo();
    return info !== null && info.number < info.totalPages - 1;
  });

  protected previousPage(): void {
    const info = this.pageInfo();
    if (info === null || !this.hasPrevious()) return;

    this.load(info.number - 1);
  }

  protected nextPage(): void {
    const info = this.pageInfo();
    if (info === null || !this.hasNext()) return;

    this.load(info.number + 1);
  }
}
