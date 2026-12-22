import { LOCALE_ID, Pipe, PipeTransform, inject } from '@angular/core';
import { formatCurrency } from '@angular/common';

@Pipe({ name: 'price' })
export class PricePipe implements PipeTransform {
  private readonly locale = inject(LOCALE_ID);

  transform(value: number, currencyCode = 'PLN'): string {
    return formatCurrency(value, this.locale, `${currencyCode} `, currencyCode);
  }
}
