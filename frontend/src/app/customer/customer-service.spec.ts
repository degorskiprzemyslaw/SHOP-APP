import { TestBed } from '@angular/core/testing';
import { CustomerService } from './customer-service';

describe('CustomerService', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({});
  });

  it('should have no customer when nothing is stored', () => {
    // when
    const service = TestBed.inject(CustomerService);

    // then
    expect(service.customerId()).toBeNull();
  });

  it('should read customer from storage when created', () => {
    // given
    localStorage.setItem('customerId', 'customer-7');

    // when
    const service = TestBed.inject(CustomerService);

    // then
    expect(service.customerId()).toBe('customer-7');
  });

  it('should store customer when customer is set', () => {
    // given
    const service = TestBed.inject(CustomerService);

    // when
    service.setCustomer('customer-2');

    // then
    expect(service.customerId()).toBe('customer-2');
    expect(localStorage.getItem('customerId')).toBe('customer-2');
  });
});
