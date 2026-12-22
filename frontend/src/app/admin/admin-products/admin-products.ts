import { Component, OnInit, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { MatTableModule } from '@angular/material/table';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatButtonModule } from '@angular/material/button';
import { ProductService } from '../../products/product-service';
import { ToastService } from '../../core/toast-service';
import { PricePipe } from '../../shared/price-pipe';
import { NewProductForm } from '../new-product-form/new-product-form';
import type { ProductResponse } from '../../models/product';
import type { Page } from '../../models/page';

const PAGE_SIZE = 10;

@Component({
  imports: [NewProductForm, PricePipe, MatTableModule, MatPaginatorModule, MatButtonModule],
  selector: 'app-admin-products',
  styleUrl: './admin-products.scss',
  templateUrl: './admin-products.html',
})
export class AdminProducts implements OnInit {
  private readonly productService = inject(ProductService);
  private readonly toast = inject(ToastService);

  protected readonly columns = ['name', 'price', 'stock', 'newStock'];

  protected readonly products = signal<ProductResponse[]>([]);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly pageInfo = signal<Page | null>(null);
  protected readonly pageSize = signal(PAGE_SIZE);
  protected readonly savingId = signal<string | null>(null);

  ngOnInit(): void {
    this.load(0);
  }

  protected onPage(event: PageEvent): void {
    this.pageSize.set(event.pageSize);
    this.load(event.pageIndex);
  }

  protected onCreated(product: ProductResponse): void {
    this.toast.show(`${product.name} was added.`);
    this.load(0);
  }

  protected saveStock(product: ProductResponse, stock: number): void {
    if (!Number.isInteger(stock) || stock < 0) {
      this.toast.show('Stock must be a whole number, 0 or more.');
      return;
    }
    if (stock === product.stock) return;

    this.savingId.set(product.id);

    this.productService.updateStock(product.id, { stock }).subscribe({
      next: (updated) => {
        this.products.update((list) => list.map((p) => (p.id === updated.id ? updated : p)));
        this.savingId.set(null);
        this.toast.show(`Stock of ${updated.name} set to ${updated.stock}.`);
      },
      error: (err: HttpErrorResponse) => {
        this.savingId.set(null);
        if (err.status === 404) {
          this.toast.show('This product no longer exists.');
        } else if (err.status !== 0 && err.status < 500) {
          this.toast.show('Could not update the stock.');
        }
      },
    });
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
