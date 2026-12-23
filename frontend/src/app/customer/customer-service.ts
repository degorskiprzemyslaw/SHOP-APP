import { Injectable, signal } from '@angular/core';

const STORAGE_KEY = 'customerId';

@Injectable({ providedIn: 'root' })
export class CustomerService {
  private readonly _customerId = signal<string | null>(localStorage.getItem(STORAGE_KEY));
  readonly customerId = this._customerId.asReadonly();

  setCustomer(customerId: string): void {
    this._customerId.set(customerId);
    localStorage.setItem(STORAGE_KEY, customerId);
  }
}
