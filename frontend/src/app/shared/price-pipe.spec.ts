import { TestBed } from '@angular/core/testing';
import { PricePipe } from './price-pipe';

describe('PricePipe', () => {
  let pipe: PricePipe;

  beforeEach(() => {
    pipe = TestBed.runInInjectionContext(() => new PricePipe());
  });

  it('should format price in PLN by default', () => {
    expect(pipe.transform(349)).toBe('PLN 349.00');
  });

  it('should format price in the given currency', () => {
    expect(pipe.transform(10.5, 'EUR')).toBe('EUR 10.50');
  });

  it('should separate thousands', () => {
    expect(pipe.transform(1234.5)).toBe('PLN 1,234.50');
  });
});
