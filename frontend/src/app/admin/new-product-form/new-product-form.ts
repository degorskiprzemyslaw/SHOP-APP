import { Component, inject, output, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import {
  FormGroupDirective,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatButtonModule } from '@angular/material/button';
import { ProductService } from '../../products/product-service';
import type { CreateProductRequest, ProductResponse } from '../../models/product';

const PRICE_PATTERN = /^\d+(\.\d{1,2})?$/;
const WHOLE_NUMBER_PATTERN = /^\d+$/;

@Component({
  imports: [ReactiveFormsModule, MatFormFieldModule, MatInputModule, MatButtonModule],
  selector: 'app-new-product-form',
  styleUrl: './new-product-form.scss',
  templateUrl: './new-product-form.html',
})
export class NewProductForm {
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly productService = inject(ProductService);

  readonly created = output<ProductResponse>();

  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

  protected readonly form = this.fb.group({
    name: ['', [Validators.required, Validators.maxLength(200)]],
    price: [
      null as number | null,
      [Validators.required, Validators.min(0), Validators.pattern(PRICE_PATTERN)],
    ],
    stock: [0, [Validators.required, Validators.min(0), Validators.pattern(WHOLE_NUMBER_PATTERN)]],
  });

  protected create(formDirective: FormGroupDirective): void {
    if (this.submitting()) return;

    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    this.submitting.set(true);
    this.errorMessage.set(null);

    const { name, price, stock } = this.form.getRawValue();
    const request: CreateProductRequest = { name: name.trim(), price: price!, stock };

    this.productService.createProduct(request).subscribe({
      next: (product) => {
        this.submitting.set(false);
        formDirective.resetForm();
        this.created.emit(product);
      },
      error: (err: HttpErrorResponse) => {
        this.submitting.set(false);
        this.errorMessage.set(
          err.status === 400
            ? 'Some fields are invalid. Check the values and try again.'
            : 'Could not create the product. Please try again.',
        );
      },
    });
  }
}
